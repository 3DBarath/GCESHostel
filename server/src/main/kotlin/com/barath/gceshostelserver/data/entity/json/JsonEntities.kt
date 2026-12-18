package com.barath.gceshostelserver.data.entity.json

import java.io.Serializable

data class WeeklyDietPlanJson(
    val monday: DailyMeals = DailyMeals(),
    val tuesday: DailyMeals = DailyMeals(),
    val wednesday: DailyMeals = DailyMeals(),
    val thursday: DailyMeals = DailyMeals(),
    val friday: DailyMeals = DailyMeals(),
    val saturday: DailyMeals = DailyMeals(),
    val sunday: DailyMeals = DailyMeals()
) : Serializable

data class DailyMeals(
    val breakfast: Boolean = false,
    val lunch: Boolean = false,
    val dinner: Boolean = false
) : Serializable

data class DailyMessStatsJson(
    val male: DailyGenderStats = DailyGenderStats(),
    val female: DailyGenderStats = DailyGenderStats(),
    val unverified: Int = 0,
    /** The same counts per gender, year and department; days saved before this was added have none. */
    val groups: List<GroupMealStats>? = null
) : Serializable

/** Meals counted for one gender, year and department (verified + plan defaults). */
data class GroupMealStats(
    val gender: String = "",
    val year: Int = 0,
    val dept: String = "",
    val breakfast: Int = 0,
    val lunch: Int = 0,
    val dinner: Int = 0,
    val unverified: Int = 0
) : Serializable

data class DailyGenderStats(
    val breakfast: MealStats = MealStats(),
    val lunch: MealStats = MealStats(),
    val dinner: MealStats = MealStats()
) : Serializable

data class MealStats(
    val verified: Int = 0,
    val auto: Int = 0,
    val total: Int = 0
) : Serializable
