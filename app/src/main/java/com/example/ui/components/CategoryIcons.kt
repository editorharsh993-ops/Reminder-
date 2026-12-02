package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object CategoryIcons {
    val options: List<CategoryIconOption> = listOf(
        CategoryIconOption("person", "Personal", Icons.Rounded.Person),
        CategoryIconOption("work", "Work", Icons.Rounded.Work),
        CategoryIconOption("school", "Study", Icons.Rounded.School),
        CategoryIconOption("favorite", "Health", Icons.Rounded.Favorite),
        CategoryIconOption("shopping_bag", "Shopping", Icons.Rounded.ShoppingBag),
        CategoryIconOption("bookmark", "Other", Icons.Rounded.Bookmark),
        CategoryIconOption("home", "Home", Icons.Rounded.Home),
        CategoryIconOption("fitness", "Fitness", Icons.Rounded.FitnessCenter),
        CategoryIconOption("flight", "Travel", Icons.Rounded.Flight),
        CategoryIconOption("star", "Priority", Icons.Rounded.Star)
    )

    fun iconForKey(key: String): ImageVector =
        options.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Bookmark
}
