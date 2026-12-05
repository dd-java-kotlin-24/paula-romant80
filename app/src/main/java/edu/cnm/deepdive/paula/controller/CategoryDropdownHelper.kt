package edu.cnm.deepdive.paula.controller

import android.content.Context
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.FrameLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.model.entity.Category

/**
 * Shared category dropdown helper supporting selection, creation, and removal
 * for both Tasks and Routines.
 */
object CategoryDropdownHelper {

    fun bind(
        context: Context,
        selector: AutoCompleteTextView,
        getCategories: () -> List<Category>,
        getSelectedId: () -> Long?,
        setSelectedId: (Long?) -> Unit,
        onCreateCategory: (String, (Category) -> Unit) -> Unit,
        onDeleteCategory: (Category, () -> Unit) -> Unit
    ) {
        fun refresh() {
            val categories = getCategories()
            val options = mutableListOf(context.getString(R.string.category_none))
            options.addAll(categories.map { it.name })
            options.add(context.getString(R.string.category_add_new))
            if (categories.isNotEmpty()) {
                options.add(context.getString(R.string.category_remove))
            }
            selector.setAdapter(
                ArrayAdapter(context, android.R.layout.simple_dropdown_item_1line, options)
            )
            val currentLabel = categories.firstOrNull { it.id == getSelectedId() }?.name
                ?: context.getString(R.string.category_none)
            selector.setText(currentLabel, false)
        }

        refresh()

        selector.setOnItemClickListener { _, _, position, _ ->
            val categories = getCategories()
            val addIndex = categories.size + 1
            val removeIndex = categories.size + 2
            when {
                position == 0 -> setSelectedId(null)
                position in 1..categories.size -> setSelectedId(categories[position - 1].id)
                position == addIndex -> {
                    refresh()
                    showCreateDialog(context) { name ->
                        onCreateCategory(name) { created ->
                            setSelectedId(created.id)
                            selector.setText(created.name, false)
                        }
                    }
                }
                position == removeIndex -> {
                    refresh()
                    showRemoveDialog(context, categories) { target ->
                        onDeleteCategory(target) {
                            if (getSelectedId() == target.id) {
                                setSelectedId(null)
                            }
                            refresh()
                        }
                    }
                }
            }
        }
    }

    private fun showCreateDialog(context: Context, onCreate: (String) -> Unit) {
        val (inputLayout, input) = DialogInputHelper.createOutlinedInput(
            context = context,
            hintText = context.getString(R.string.hint_category_name)
        )
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        val padPx = (24 * context.resources.displayMetrics.density).toInt()
        val container = FrameLayout(context).apply {
            setPadding(padPx, padPx / 2, padPx, 0)
            addView(inputLayout)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.title_new_category)
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = input.text?.toString()?.trim().orEmpty()
                if (name.isNotEmpty()) {
                    onCreate(name)
                }
            }
            .show()
    }

    private fun showRemoveDialog(
        context: Context,
        categories: List<Category>,
        onConfirmDelete: (Category) -> Unit
    ) {
        if (categories.isEmpty()) return
        if (categories.size == 1) {
            val target = categories.first()
            MaterialAlertDialogBuilder(context)
                .setTitle(R.string.title_remove_category)
                .setMessage(context.getString(R.string.confirm_remove_category, target.name))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_delete) { _, _ ->
                    onConfirmDelete(target)
                }
                .show()
            return
        }
        var selectedIndex = 0
        val names = categories.map { it.name }.toTypedArray()
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.title_remove_category)
            .setSingleChoiceItems(names, 0) { _, which ->
                selectedIndex = which
            }
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                onConfirmDelete(categories[selectedIndex])
            }
            .show()
    }
}
