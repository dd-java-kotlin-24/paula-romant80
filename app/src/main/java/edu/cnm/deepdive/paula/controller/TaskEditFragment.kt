/*
 *  Copyright 2026 CNM Ingenuity, Inc.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package edu.cnm.deepdive.paula.controller

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.navArgs
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.FragmentTaskEditBinding
import edu.cnm.deepdive.paula.model.entity.Category
import edu.cnm.deepdive.paula.model.entity.Task
import edu.cnm.deepdive.paula.viewmodel.TaskViewModel
import edu.cnm.deepdive.paula.viewmodel.UserViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Dialog controller for creating and modifying task items with category, priority, and due dates.
 */
@AndroidEntryPoint
class TaskEditFragment : DialogFragment() {

    private var _binding: FragmentTaskEditBinding? = null
    private val binding get() = _binding!!

    private val args: TaskEditFragmentArgs by navArgs()
    private val taskViewModel: TaskViewModel by viewModels()
    private val userViewModel: UserViewModel by activityViewModels()

    private var currentTask: Task? = null
    private var selectedDueDate: Instant? = null
    private var selectedCategoryId: Long? = null
    private var availableCategories: List<Category> = emptyList()
    private var attachedPhotoUri: Uri? = null
    private var pendingCameraUri: Uri? = null

    private val takePhotoLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            attachedPhotoUri = pendingCameraUri
            showAttachedPhoto(attachedPhotoUri)
        }
    }

    private val pickPhotoLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            copyToAppStorageAndAttach(uri)
        }
    }

    private val dateFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTaskEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            val width = (resources.displayMetrics.widthPixels * 0.92).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupInitialMode()
        if (savedInstanceState != null) {
            restoreDraftState(savedInstanceState)
        }
        setupListeners()
        observeViewModel()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ATTACHED_PHOTO_URI, attachedPhotoUri?.toString())
        outState.putString(STATE_PENDING_CAMERA_URI, pendingCameraUri?.toString())
        selectedDueDate?.let { outState.putLong(STATE_DUE_DATE_MILLIS, it.toEpochMilli()) }
        selectedCategoryId?.let { outState.putLong(STATE_CATEGORY_ID, it) }
    }

    private fun restoreDraftState(savedState: Bundle) {
        savedState.getString(STATE_ATTACHED_PHOTO_URI)?.let { uriStr ->
            attachedPhotoUri = Uri.parse(uriStr)
            showAttachedPhoto(attachedPhotoUri)
        }
        savedState.getString(STATE_PENDING_CAMERA_URI)?.let { uriStr ->
            pendingCameraUri = Uri.parse(uriStr)
        }
        if (savedState.containsKey(STATE_DUE_DATE_MILLIS)) {
            selectedDueDate = Instant.ofEpochMilli(savedState.getLong(STATE_DUE_DATE_MILLIS))
            binding.dueDateInput.setText(dateFormatter.format(selectedDueDate))
        }
        if (savedState.containsKey(STATE_CATEGORY_ID)) {
            selectedCategoryId = savedState.getLong(STATE_CATEGORY_ID)
        }
    }

    companion object {
        private const val STATE_ATTACHED_PHOTO_URI = "attached_photo_uri"
        private const val STATE_PENDING_CAMERA_URI = "pending_camera_uri"
        private const val STATE_DUE_DATE_MILLIS = "due_date_millis"
        private const val STATE_CATEGORY_ID = "category_id"
    }

    private fun setupInitialMode() {
        if (args.taskId > 0L) {
            binding.headerTitle.setText(R.string.title_task_edit)
            binding.deleteButton.isVisible = true
        } else {
            binding.headerTitle.setText(R.string.title_task_new)
            binding.deleteButton.isVisible = false
            binding.chipPriorityMedium.isChecked = true
        }
    }

    private fun setupListeners() {
        binding.cancelButton.setOnClickListener {
            dismiss()
        }

        binding.saveButton.setOnClickListener {
            saveTask()
        }

        binding.deleteButton.setOnClickListener {
            confirmDelete()
        }

        binding.dueDateInput.setOnClickListener {
            showDatePicker()
        }

        binding.dueDateLayout.setStartIconOnClickListener {
            showDatePicker()
        }

        binding.dueDateLayout.setEndIconOnClickListener {
            selectedDueDate = null
            binding.dueDateInput.text = null
        }

        binding.categorySelector.setOnItemClickListener { _, _, position, _ ->
            if (position == availableCategories.size + 1) {
                val currentLabel = availableCategories.find { it.id == selectedCategoryId }?.name
                    ?: getString(R.string.category_none)
                binding.categorySelector.setText(currentLabel, false)
                showCreateCategoryDialog()
            } else {
                selectedCategoryId = if (position == 0) {
                    null
                } else {
                    availableCategories.getOrNull(position - 1)?.id
                }
            }
        }

        binding.btnTakePhoto.setOnClickListener {
            launchCamera()
        }

        binding.btnChoosePhoto.setOnClickListener {
            pickPhotoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnRetakePhoto.setOnClickListener {
            launchCamera()
        }

        binding.btnRemovePhoto.setOnClickListener {
            attachedPhotoUri = null
            showAttachedPhoto(null)
        }

        binding.photoPreview.setOnClickListener {
            attachedPhotoUri?.let { uri ->
                showFullScreenPhoto(uri)
            }
        }
    }

    private fun showFullScreenPhoto(uri: Uri) {
        val imageView = android.widget.ImageView(requireContext()).apply {
            adjustViewBounds = true
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            val bitmap = loadScaledBitmap(uri, 1920, 1920)
            if (bitmap != null) {
                setImageBitmap(bitmap)
            } else {
                setImageURI(uri)
            }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setView(imageView)
            .setPositiveButton(R.string.action_close, null)
            .show()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    taskViewModel.categories.collect { categories ->
                        availableCategories = categories
                        setupCategoryDropdown()
                    }
                }
                if (args.taskId > 0L) {
                    launch {
                        taskViewModel.editingTask.collect { task ->
                            if (task != null && currentTask == null) {
                                currentTask = task
                                populateFields(task)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun setupCategoryDropdown() {
        val categoryNames = mutableListOf(getString(R.string.category_none))
        categoryNames.addAll(availableCategories.map { it.name })
        categoryNames.add(getString(R.string.category_add_new))
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, categoryNames)
        binding.categorySelector.setAdapter(adapter)

        val activeCatId = currentTask?.categoryId ?: selectedCategoryId
        if (activeCatId != null) {
            val matchingCat = availableCategories.find { it.id == activeCatId }
            if (matchingCat != null) {
                selectedCategoryId = matchingCat.id
                binding.categorySelector.setText(matchingCat.name, false)
            }
        }
    }

    private fun showCreateCategoryDialog() {
        val input = android.widget.EditText(requireContext()).apply {
            hint = getString(R.string.hint_category_name)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        val padPx = (24 * resources.displayMetrics.density).toInt()
        val container = android.widget.FrameLayout(requireContext()).apply {
            setPadding(padPx, padPx / 2, padPx, 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.title_new_category)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    taskViewModel.createCategory(name) { created ->
                        selectedCategoryId = created.id
                        binding.categorySelector.setText(created.name, false)
                    }
                }
            }
            .show()
    }

    private fun populateFields(task: Task) {
        binding.titleInput.setText(task.title)
        binding.notesInput.setText(task.notes)
        selectedDueDate = task.dueDate
        if (task.dueDate != null) {
            binding.dueDateInput.setText(dateFormatter.format(task.dueDate))
        } else {
            binding.dueDateInput.text = null
        }

        when (task.priority) {
            2 -> binding.chipPriorityHigh.isChecked = true
            0 -> binding.chipPriorityLow.isChecked = true
            else -> binding.chipPriorityMedium.isChecked = true
        }

        if (task.categoryId != null) {
            val matchingCat = availableCategories.find { it.id == task.categoryId }
            if (matchingCat != null) {
                selectedCategoryId = matchingCat.id
                binding.categorySelector.setText(matchingCat.name, false)
            }
        } else {
            selectedCategoryId = null
            binding.categorySelector.setText(getString(R.string.category_none), false)
        }

        if (!task.photoUri.isNullOrBlank()) {
            attachedPhotoUri = Uri.parse(task.photoUri)
            showAttachedPhoto(attachedPhotoUri)
        } else {
            attachedPhotoUri = null
            showAttachedPhoto(null)
        }

        binding.tutorialUrlInput.setText(task.tutorialUrl.orEmpty())
    }

    private fun launchCamera() {
        try {
            val context = requireContext()
            val picturesDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            val photoFile = File.createTempFile("proof_${System.currentTimeMillis()}_", ".jpg", picturesDir)
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, photoFile)
            pendingCameraUri = uri
            takePhotoLauncher.launch(uri)
        } catch (_: Exception) {
            Toast.makeText(requireContext(), R.string.error_photo_attach, Toast.LENGTH_SHORT).show()
        }
    }

    private fun copyToAppStorageAndAttach(sourceUri: Uri) {
        try {
            val context = requireContext()
            val picturesDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            val targetFile = File(picturesDir, "task_photo_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            val authority = "${context.packageName}.fileprovider"
            val permanentUri = FileProvider.getUriForFile(context, authority, targetFile)
            attachedPhotoUri = permanentUri
            showAttachedPhoto(permanentUri)
        } catch (_: Exception) {
            Toast.makeText(requireContext(), R.string.error_photo_attach, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAttachedPhoto(uri: Uri?) {
        if (uri == null) {
            binding.photoPreview.setImageDrawable(null)
            binding.photoPreviewCard.isVisible = false
            binding.photoActionContainer.isVisible = true
        } else {
            val bitmap = loadScaledBitmap(uri)
            if (bitmap != null) {
                binding.photoPreview.setImageBitmap(bitmap)
            } else {
                binding.photoPreview.setImageURI(uri)
            }
            binding.photoPreviewCard.isVisible = true
            binding.photoActionContainer.isVisible = false
        }
    }

    @Suppress("DEPRECATION")
    private fun loadScaledBitmap(uri: Uri, maxWidth: Int = 1080, maxHeight: Int = 1080): Bitmap? {
        val context = context ?: return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val size = info.size
                    val widthRatio = size.width.toFloat() / maxWidth
                    val heightRatio = size.height.toFloat() / maxHeight
                    val maxRatio = maxOf(widthRatio, heightRatio)
                    if (maxRatio > 1.0f) {
                        val targetWidth = (size.width / maxRatio).toInt().coerceAtLeast(1)
                        val targetHeight = (size.height / maxRatio).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetWidth, targetHeight)
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, options)
                    var inSampleSize = 1
                    if (options.outHeight > maxHeight || options.outWidth > maxWidth) {
                        val halfHeight = options.outHeight / 2
                        val halfWidth = options.outWidth / 2
                        while ((halfHeight / inSampleSize) >= maxHeight && (halfWidth / inSampleSize) >= maxWidth) {
                            inSampleSize *= 2
                        }
                    }
                    val decodeOptions = BitmapFactory.Options().apply {
                        this.inSampleSize = inSampleSize
                    }
                    context.contentResolver.openInputStream(uri)?.use { secondStream ->
                        BitmapFactory.decodeStream(secondStream, null, decodeOptions)
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun showDatePicker() {
        val currentSelection = selectedDueDate?.toEpochMilli()
            ?: MaterialDatePicker.todayInUtcMilliseconds()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.label_due_date)
            .setSelection(currentSelection)
            .build()

        picker.addOnPositiveButtonClickListener { epochMilli ->
            val pickedDate = Instant.ofEpochMilli(epochMilli)
                .atZone(java.time.ZoneOffset.UTC)
                .toLocalDate()
            val existingTime = selectedDueDate
                ?.atZone(ZoneId.systemDefault())
                ?.toLocalTime()
                ?: java.time.LocalTime.of(12, 0)
            val is24Hour = android.text.format.DateFormat.is24HourFormat(requireContext())
            val timePicker = com.google.android.material.timepicker.MaterialTimePicker.Builder()
                .setTimeFormat(
                    if (is24Hour) com.google.android.material.timepicker.TimeFormat.CLOCK_24H
                    else com.google.android.material.timepicker.TimeFormat.CLOCK_12H
                )
                .setHour(existingTime.hour)
                .setMinute(existingTime.minute)
                .setTitleText(R.string.label_due_date)
                .build()
            timePicker.addOnPositiveButtonClickListener {
                val localDateTime = pickedDate.atTime(timePicker.hour, timePicker.minute)
                selectedDueDate = localDateTime.atZone(ZoneId.systemDefault()).toInstant()
                binding.dueDateInput.setText(dateFormatter.format(selectedDueDate))
            }
            timePicker.show(parentFragmentManager, "task_due_time_picker")
        }

        picker.show(parentFragmentManager, "task_due_date_picker")
    }

    private fun saveTask() {
        val title = binding.titleInput.text?.toString()?.trim().orEmpty()
        if (title.isBlank()) {
            binding.titleLayout.error = getString(R.string.error_task_title_required)
            binding.titleInput.requestFocus()
            return
        } else {
            binding.titleLayout.error = null
        }

        val priority = when (binding.priorityChipGroup.checkedChipId) {
            R.id.chip_priority_high -> 2
            R.id.chip_priority_low -> 0
            else -> 1
        }
        val notes = binding.notesInput.text?.toString()?.trim()
        val tutorialUrl = binding.tutorialUrlInput.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }

        binding.saveButton.isEnabled = false

        val userId = userViewModel.currentUser.value?.id ?: 1L
        val photoUriString = attachedPhotoUri?.toString()
        val taskToSave = currentTask?.copy(
            title = title,
            categoryId = selectedCategoryId,
            dueDate = selectedDueDate,
            priority = priority,
            notes = if (notes.isNullOrBlank()) null else notes,
            photoUri = photoUriString,
            tutorialUrl = tutorialUrl
        ) ?: Task(
            userId = userId,
            title = title,
            categoryId = selectedCategoryId,
            dueDate = selectedDueDate,
            priority = priority,
            notes = if (notes.isNullOrBlank()) null else notes,
            photoUri = photoUriString,
            tutorialUrl = tutorialUrl
        )

        taskViewModel.save(taskToSave) {
            dismiss()
        }
    }

    private fun confirmDelete() {
        val task = currentTask ?: return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_delete_task_title)
            .setMessage(R.string.dialog_delete_task_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                taskViewModel.remove(task)
                dismiss()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}
