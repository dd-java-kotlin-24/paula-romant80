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
package edu.cnm.deepdive.paula.adapter

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.ItemTaskCardBinding
import edu.cnm.deepdive.paula.model.entity.Task
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * ListAdapter presenting Task entities with DiffUtil animation, completion toggles,
 * and click interactions.
 */
class TaskAdapter(
    private val onTaskClick: (Task) -> Unit,
    private val onTaskChecked: (Task, Boolean) -> Unit,
    private val onHowToClick: (Task) -> Unit
) : ListAdapter<Task, TaskAdapter.TaskViewHolder>(TaskDiffCallback) {

    private var categoryNames: Map<Long, String> = emptyMap()

    fun setCategories(categories: Map<Long, String>) {
        categoryNames = categories
        notifyDataSetChanged()
    }

    private val dateFormatter = DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TaskViewHolder(
        private val binding: ItemTaskCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(task: Task) {
            // Task Title & Completion Strikethrough
            binding.taskTitle.text = task.title
            if (task.isCompleted) {
                binding.taskTitle.paintFlags = binding.taskTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                binding.taskTitle.alpha = 0.55f
            } else {
                binding.taskTitle.paintFlags = binding.taskTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                binding.taskTitle.alpha = 1.0f
            }

            // Checkbox with listener detach to prevent view recycling glitches
            binding.completedCheck.setOnCheckedChangeListener(null)
            binding.completedCheck.isChecked = task.isCompleted
            binding.completedCheck.setOnCheckedChangeListener { _, isChecked ->
                onTaskChecked(task, isChecked)
            }

            // Notes Preview
            if (!task.notes.isNullOrBlank()) {
                binding.taskNotes.text = task.notes
                binding.taskNotes.visibility = View.VISIBLE
            } else {
                binding.taskNotes.visibility = View.GONE
            }

            // Due Date
            if (task.dueDate != null) {
                binding.dueDate.text = dateFormatter.format(task.dueDate)
                binding.dueDate.visibility = View.VISIBLE
            } else {
                binding.dueDate.visibility = View.GONE
            }

            // Priority Indicator & Urgency Color (0 = Low/Green, 1 = Med/Yellow, 2 = High/Red)
            val context = binding.root.context
            val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val (label, strokeColor, badgeTextColor) = when {
                task.priority >= 2 -> Triple(
                    context.getString(R.string.priority_high),
                    if (isNight) Color.parseColor("#EF5350") else Color.parseColor("#D32F2F"),
                    if (isNight) Color.parseColor("#FFCDD2") else Color.parseColor("#B71C1C")
                )
                task.priority == 1 -> Triple(
                    context.getString(R.string.priority_medium),
                    if (isNight) Color.parseColor("#FFD54F") else Color.parseColor("#F9A825"),
                    if (isNight) Color.parseColor("#FFE082") else Color.parseColor("#8D5B00")
                )
                else -> Triple(
                    context.getString(R.string.priority_low),
                    if (isNight) Color.parseColor("#66BB6A") else Color.parseColor("#2E7D32"),
                    if (isNight) Color.parseColor("#C8E6C9") else Color.parseColor("#1B5E20")
                )
            }
            val cardAlpha = if (task.isCompleted) 14 else 30
            val badgeAlpha = if (task.isCompleted) 22 else 42
            val cardTint = Color.argb(cardAlpha, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))
            val badgeBg = Color.argb(badgeAlpha, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))

            binding.cardView.strokeColor = strokeColor
            binding.cardView.setCardBackgroundColor(cardTint)
            binding.priorityBadge.text = label
            binding.priorityBadge.setTextColor(badgeTextColor)
            binding.priorityBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12f * context.resources.displayMetrics.density
                setColor(badgeBg)
            }
            binding.priorityBadge.visibility = View.VISIBLE

            // Category Chip
            val categoryName = task.categoryId?.let { categoryNames[it] }
            if (!categoryName.isNullOrBlank()) {
                binding.categoryChip.text = categoryName
                binding.categoryChip.isVisible = true
            } else {
                binding.categoryChip.isVisible = false
            }

            // Photo Proof Indicator
            binding.photoIndicator.isVisible = !task.photoUri.isNullOrBlank()

            // How-To Learning Guide Action
            binding.howToChip.setOnClickListener {
                onHowToClick(task)
            }

            // Entire Card Click
            binding.root.setOnClickListener {
                onTaskClick(task)
            }
        }
    }

    object TaskDiffCallback : DiffUtil.ItemCallback<Task>() {
        override fun areItemsTheSame(oldItem: Task, newItem: Task): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Task, newItem: Task): Boolean =
            oldItem == newItem
    }

}
