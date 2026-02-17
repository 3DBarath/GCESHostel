package com.barath.gceshostelserver.controller

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostelserver.config.WebConfig
import com.barath.gceshostelserver.data.entity.DailyConfirmationTrackerEntity
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity
import com.barath.gceshostelserver.data.entity.json.DailyMeals
import com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson
import com.barath.gceshostelserver.repository.DailyConfirmationRepository
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.security.SecurityService
import com.barath.gceshostelserver.service.UserDisableService
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.ComponentScan
import org.springframework.context.annotation.FilterType
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.time.Instant
import java.time.LocalDate
import java.util.*

@WebMvcTest(
    controllers = [SmartFoodController::class],
    excludeFilters = [
        ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = [WebConfig::class])
    ]
)
@AutoConfigureMockMvc(addFilters = false)
class SmartFoodControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockitoBean
    private lateinit var weeklyDietPlanRepository: WeeklyDietPlanRepository

    @MockitoBean
    private lateinit var studentDailyStatusRepository: StudentDailyStatusRepository

    @MockitoBean
    private lateinit var userRepository: UserRepository

    @MockitoBean
    private lateinit var dailyConfirmationRepository: DailyConfirmationRepository

    @MockitoBean
    private lateinit var jwtUtils: JwtUtils

    @MockitoBean
    private lateinit var securityService: SecurityService

    @MockitoBean
    private lateinit var userDisableService: UserDisableService

    @MockitoBean
    private lateinit var sessionRepository: com.barath.gceshostelserver.repository.SessionRepository

    private val studentId = "student-123"
    private val student = StudentEntity(
        id = studentId,
        name = "John Doe",
        dept = "CSE",
        year = 3,
        gender = "MALE",
        isProfileComplete = true,
        password = "encoded",
        admin_level = "NONE"
    )

    @BeforeEach
    fun setUp() {
    }

    @Test
    fun `updateWeeklyPlan returns 404 when user not found`() {
        val request = WeeklyDietPlanRequest(
            userId = "nonexistent",
            mon_bf = true, mon_ln = true, mon_dn = true,
            tue_bf = true, tue_ln = true, tue_dn = true,
            wed_bf = true, wed_ln = true, wed_dn = true,
            thu_bf = true, thu_ln = true, thu_dn = true,
            fri_bf = true, fri_ln = true, fri_dn = true,
            sat_bf = true, sat_ln = true, sat_dn = true,
            sun_bf = true, sun_ln = true, sun_dn = true
        )

        `when`(userRepository.findById("nonexistent")).thenReturn(Optional.empty())

        mockMvc.perform(
            post("/api/smart/weekly")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `updateWeeklyPlan returns 403 when user is not a student`() {
        val request = WeeklyDietPlanRequest(
            userId = "staff-1",
            mon_bf = true, mon_ln = true, mon_dn = true,
            tue_bf = true, tue_ln = true, tue_dn = true,
            wed_bf = true, wed_ln = true, wed_dn = true,
            thu_bf = true, thu_ln = true, thu_dn = true,
            fri_bf = true, fri_ln = true, fri_dn = true,
            sat_bf = true, sat_ln = true, sat_dn = true,
            sun_bf = true, sun_ln = true, sun_dn = true
        )

        val nonStudent = com.barath.gceshostelserver.data.entity.StaffEntity(
            id = "staff-1",
            name = "Staff",
            password = "pass",
            role = "STAFF"
        )

        `when`(userRepository.findById("staff-1")).thenReturn(Optional.of(nonStudent))

        mockMvc.perform(
            post("/api/smart/weekly")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `updateWeeklyPlan creates new plan when none exists`() {
        val request = createFullWeeklyRequest(studentId)

        `when`(userRepository.findById(studentId)).thenReturn(Optional.of(student))
        `when`(weeklyDietPlanRepository.findById(studentId)).thenReturn(Optional.empty())
        `when`(weeklyDietPlanRepository.save(Mockito.any(WeeklyDietPlanEntity::class.java))).thenAnswer { it.arguments[0] }

        mockMvc.perform(
            post("/api/smart/weekly")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(content().contentType("application/json"))
            .andExpect(jsonPath("$").value("Weekly plan updated"))

        verify(weeklyDietPlanRepository, Mockito.times(2)).save(Mockito.any(WeeklyDietPlanEntity::class.java))
    }

    @Test
    fun `updateWeeklyPlan updates existing plan`() {
        val request = createFullWeeklyRequest(studentId)
        val existingPlan = WeeklyDietPlanEntity(studentId, student).apply {
            mealPreferences = WeeklyDietPlanJson(
                monday = DailyMeals(false, false, false),
                tuesday = DailyMeals(false, false, false),
                wednesday = DailyMeals(false, false, false),
                thursday = DailyMeals(false, false, false),
                friday = DailyMeals(false, false, false),
                saturday = DailyMeals(false, false, false),
                sunday = DailyMeals(false, false, false)
            )
        }

        `when`(userRepository.findById(studentId)).thenReturn(Optional.of(student))
        `when`(weeklyDietPlanRepository.findById(studentId)).thenReturn(Optional.of(existingPlan))
        `when`(weeklyDietPlanRepository.save(Mockito.any(WeeklyDietPlanEntity::class.java))).thenAnswer { it.arguments[0] }

        mockMvc.perform(
            post("/api/smart/weekly")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").value("Weekly plan updated"))

        verify(weeklyDietPlanRepository, Mockito.times(2)).save(existingPlan)
    }


    @Test
    fun `getWeeklyPlan returns 404 when user not found`() {
        `when`(userRepository.findById("nonexistent")).thenReturn(Optional.empty())

        mockMvc.perform(get("/api/smart/weekly/nonexistent"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `getWeeklyPlan returns 403 when user is not a student`() {
        val nonStudent = com.barath.gceshostelserver.data.entity.StaffEntity(
            id = "staff-1",
            name = "Staff",
            password = "pass",
            role = "STAFF"
        )
        `when`(userRepository.findById("staff-1")).thenReturn(Optional.of(nonStudent))

        mockMvc.perform(get("/api/smart/weekly/staff-1"))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `getWeeklyPlan returns existing plan`() {
        val planEntity = WeeklyDietPlanEntity(studentId, student).apply {
            mealPreferences = WeeklyDietPlanJson(
                monday = DailyMeals(true, false, true),
                tuesday = DailyMeals(false, true, false),
                wednesday = DailyMeals(true, true, true),
                thursday = DailyMeals(false, false, false),
                friday = DailyMeals(true, true, true),
                saturday = DailyMeals(true, false, true),
                sunday = DailyMeals(false, true, false)
            )
        }

        `when`(userRepository.findById(studentId)).thenReturn(Optional.of(student))
        `when`(weeklyDietPlanRepository.findById(studentId)).thenReturn(Optional.of(planEntity))

        mockMvc.perform(get("/api/smart/weekly/{userId}", studentId))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.mon_bf").value(true))
            .andExpect(jsonPath("$.mon_dn").value(true))
            .andExpect(jsonPath("$.tue_ln").value(true))
            .andExpect(jsonPath("$.wed_bf").value(true))
            .andExpect(jsonPath("$.wed_dn").value(true))
            .andExpect(jsonPath("$.fri_bf").value(true))
            .andExpect(jsonPath("$.sun_ln").value(true))
    }

    @Test
    fun `getWeeklyPlan returns default plan when none exists`() {
        `when`(userRepository.findById(studentId)).thenReturn(Optional.of(student))
        `when`(weeklyDietPlanRepository.findById(studentId)).thenReturn(Optional.empty())

        mockMvc.perform(get("/api/smart/weekly/{userId}", studentId))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.mon_bf").value(false))
            .andExpect(jsonPath("$.tue_ln").value(false))
            .andExpect(jsonPath("$.sun_dn").value(false))
    }


    @Test
    fun `getNextDayStatus returns 404 when user not found`() {
        `when`(userRepository.findById("nonexistent")).thenReturn(Optional.empty())

        mockMvc.perform(get("/api/smart/next-day/nonexistent"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `getNextDayStatus returns 403 when user is not a student`() {
        val nonStudent = com.barath.gceshostelserver.data.entity.StaffEntity(
            id = "staff-1",
            name = "Staff",
            password = "pass",
            role = "STAFF"
        )
        `when`(userRepository.findById("staff-1")).thenReturn(Optional.of(nonStudent))

        mockMvc.perform(get("/api/smart/next-day/staff-1"))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `getNextDayStatus returns status with no confirmation today`() {
        val statusEntity = StudentDailyStatusEntity(studentId, student).apply {
            next_day_bf = true
            next_day_ln = false
            next_day_dn = true
        }

        `when`(userRepository.findById(studentId)).thenReturn(Optional.of(student))
        `when`(studentDailyStatusRepository.findById(studentId)).thenReturn(Optional.of(statusEntity))
        `when`(dailyConfirmationRepository.findByUserIdAndConfirmationDate(studentId, LocalDate.now()))
            .thenReturn(null)

        mockMvc.perform(get("/api/smart/next-day/{userId}", studentId))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.next_day_bf").value(true))
            .andExpect(jsonPath("$.next_day_ln").value(false))
            .andExpect(jsonPath("$.next_day_dn").value(true))
    }

    @Test
    fun `getNextDayStatus returns status with confirmation today`() {
        val statusEntity = StudentDailyStatusEntity(studentId, student).apply {
            next_day_bf = false
            next_day_ln = true
            next_day_dn = false
        }
        val tracker = DailyConfirmationTrackerEntity(
            userId = studentId,
            confirmationDate = LocalDate.now(),
            confirmationCount = 3,
            lastConfirmedAt = Instant.now()
        )

        `when`(userRepository.findById(studentId)).thenReturn(Optional.of(student))
        `when`(studentDailyStatusRepository.findById(studentId)).thenReturn(Optional.of(statusEntity))
        `when`(dailyConfirmationRepository.findByUserIdAndConfirmationDate(studentId, LocalDate.now()))
            .thenReturn(tracker)

        mockMvc.perform(get("/api/smart/next-day/{userId}", studentId))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.next_day_bf").value(false))
            .andExpect(jsonPath("$.next_day_ln").value(true))
            .andExpect(jsonPath("$.next_day_dn").value(false))
            .andExpect(jsonPath("$.confirmationCount").value(3))
            .andExpect(jsonPath("$.hasConfirmedToday").value(true))
    }


    @Test
    fun `updateNextDayStatus returns 404 when user not found`() {
        val request =
            DailyStatusRequest(userId = "nonexistent", next_day_bf = true, next_day_ln = true, next_day_dn = true)

        `when`(userRepository.findByIdForUpdate("nonexistent")).thenReturn(Optional.empty())

        mockMvc.perform(
            post("/api/smart/next-day")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `updateNextDayStatus returns 403 when user is not a student`() {
        val request = DailyStatusRequest(userId = "staff-1", next_day_bf = true, next_day_ln = true, next_day_dn = true)
        val nonStudent = com.barath.gceshostelserver.data.entity.StaffEntity(
            id = "staff-1",
            name = "Staff",
            password = "pass",
            role = "STAFF"
        )

        `when`(userRepository.findByIdForUpdate("staff-1")).thenReturn(Optional.of(nonStudent))

        mockMvc.perform(
            post("/api/smart/next-day")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `updateNextDayStatus returns bad request when confirmation limit reached`() {
        val request = DailyStatusRequest(userId = studentId, next_day_bf = true, next_day_ln = true, next_day_dn = true)
        val tracker = DailyConfirmationTrackerEntity(
            userId = studentId,
            confirmationDate = LocalDate.now(),
            confirmationCount = 5,
            lastConfirmedAt = Instant.now()
        )

        `when`(userRepository.findByIdForUpdate(studentId)).thenReturn(Optional.of(student))
        `when`(dailyConfirmationRepository.findByUserIdAndConfirmationDate(studentId, LocalDate.now()))
            .thenReturn(tracker)

        mockMvc.perform(
            post("/api/smart/next-day")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.next_day_bf").value(false))
            .andExpect(jsonPath("$.next_day_ln").value(false))
            .andExpect(jsonPath("$.next_day_dn").value(false))
            .andExpect(jsonPath("$.confirmationCount").value(5))
            .andExpect(jsonPath("$.hasConfirmedToday").value(true))
    }

    @Test
    fun `updateNextDayStatus creates new tracker when none exists`() {
        val request =
            DailyStatusRequest(userId = studentId, next_day_bf = true, next_day_ln = false, next_day_dn = true)
        val statusEntity = StudentDailyStatusEntity(studentId, student)

        `when`(userRepository.findByIdForUpdate(studentId)).thenReturn(Optional.of(student))
        `when`(dailyConfirmationRepository.findByUserIdAndConfirmationDate(studentId, LocalDate.now()))
            .thenReturn(null)
        `when`(studentDailyStatusRepository.findByStudentIdForUpdate(studentId))
            .thenReturn(Optional.of(statusEntity))
        `when`(dailyConfirmationRepository.save(Mockito.any(DailyConfirmationTrackerEntity::class.java)))
            .thenAnswer { it.arguments[0] }
        `when`(studentDailyStatusRepository.save(Mockito.any(StudentDailyStatusEntity::class.java)))
            .thenAnswer { it.arguments[0] }

        mockMvc.perform(
            post("/api/smart/next-day")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.next_day_bf").value(true))
            .andExpect(jsonPath("$.next_day_ln").value(false))
            .andExpect(jsonPath("$.next_day_dn").value(true))
            .andExpect(jsonPath("$.confirmationCount").value(1))
            .andExpect(jsonPath("$.hasConfirmedToday").value(true))

        verify(dailyConfirmationRepository).save(Mockito.any(DailyConfirmationTrackerEntity::class.java))
        verify(studentDailyStatusRepository).save(Mockito.any(StudentDailyStatusEntity::class.java))
    }

    @Test
    fun `updateNextDayStatus updates existing tracker and status`() {
        val request =
            DailyStatusRequest(userId = studentId, next_day_bf = false, next_day_ln = true, next_day_dn = false)
        val tracker = DailyConfirmationTrackerEntity(
            userId = studentId,
            confirmationDate = LocalDate.now(),
            confirmationCount = 2,
            lastConfirmedAt = Instant.now().minusSeconds(3600)
        )
        val statusEntity = StudentDailyStatusEntity(studentId, student).apply {
            next_day_bf = false
            next_day_ln = false
            next_day_dn = false
        }

        `when`(userRepository.findByIdForUpdate(studentId)).thenReturn(Optional.of(student))
        `when`(dailyConfirmationRepository.findByUserIdAndConfirmationDate(studentId, LocalDate.now()))
            .thenReturn(tracker)
        `when`(studentDailyStatusRepository.findByStudentIdForUpdate(studentId))
            .thenReturn(Optional.of(statusEntity))
        `when`(dailyConfirmationRepository.save(Mockito.any(DailyConfirmationTrackerEntity::class.java)))
            .thenAnswer { it.arguments[0] }
        `when`(studentDailyStatusRepository.save(Mockito.any(StudentDailyStatusEntity::class.java)))
            .thenAnswer { it.arguments[0] }

        mockMvc.perform(
            post("/api/smart/next-day")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.next_day_bf").value(false))
            .andExpect(jsonPath("$.next_day_ln").value(true))
            .andExpect(jsonPath("$.next_day_dn").value(false))
            .andExpect(jsonPath("$.confirmationCount").value(3))
            .andExpect(jsonPath("$.hasConfirmedToday").value(true))

        verify(dailyConfirmationRepository).save(tracker)
        verify(studentDailyStatusRepository).save(statusEntity)
    }


    @Test
    fun `getTomorrowStats returns correct statistics`() {
        `when`(studentDailyStatusRepository.countNextDayBreakfast()).thenReturn(50)
        `when`(studentDailyStatusRepository.countNextDayLunch()).thenReturn(45)
        `when`(studentDailyStatusRepository.countNextDayDinner()).thenReturn(40)

        val bfStats = listOf(
            arrayOf<Any>("MALE", 30L),
            arrayOf<Any>("FEMALE", 20L)
        )
        val lnStats = listOf(
            arrayOf<Any>("MALE", 25L),
            arrayOf<Any>("FEMALE", 20L)
        )
        val dnStats = listOf(
            arrayOf<Any>("MALE", 22L),
            arrayOf<Any>("FEMALE", 18L)
        )

        val bfVerifiedStats = listOf(
            arrayOf<Any>("MALE", 10L),
            arrayOf<Any>("FEMALE", 8L)
        )
        val lnVerifiedStats = listOf(
            arrayOf<Any>("MALE", 12L),
            arrayOf<Any>("FEMALE", 9L)
        )
        val dnVerifiedStats = listOf(
            arrayOf<Any>("MALE", 11L),
            arrayOf<Any>("FEMALE", 7L)
        )

        `when`(studentDailyStatusRepository.countNextDayBreakfastByGender()).thenReturn(bfStats)
        `when`(studentDailyStatusRepository.countNextDayLunchByGender()).thenReturn(lnStats)
        `when`(studentDailyStatusRepository.countNextDayDinnerByGender()).thenReturn(dnStats)

        `when`(studentDailyStatusRepository.countVerifiedNextDayBreakfastByGender()).thenReturn(bfVerifiedStats)
        `when`(studentDailyStatusRepository.countVerifiedNextDayLunchByGender()).thenReturn(lnVerifiedStats)
        `when`(studentDailyStatusRepository.countVerifiedNextDayDinnerByGender()).thenReturn(dnVerifiedStats)

        `when`(studentDailyStatusRepository.countUnverified()).thenReturn(5)

        mockMvc.perform(get("/api/smart/stats/tomorrow"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.total_bf").value(50))
            .andExpect(jsonPath("$.total_ln").value(45))
            .andExpect(jsonPath("$.total_dn").value(40))
            .andExpect(jsonPath("$.male_bf").value(30))
            .andExpect(jsonPath("$.female_bf").value(20))
            .andExpect(jsonPath("$.male_ln").value(25))
            .andExpect(jsonPath("$.female_ln").value(20))
            .andExpect(jsonPath("$.male_dn").value(22))
            .andExpect(jsonPath("$.female_dn").value(18))

            .andExpect(jsonPath("$.male_bf_verified").value(10))
            .andExpect(jsonPath("$.male_bf_auto").value(20))
            .andExpect(jsonPath("$.female_bf_verified").value(8))
            .andExpect(jsonPath("$.female_bf_auto").value(12))

            .andExpect(jsonPath("$.male_ln_verified").value(12))
            .andExpect(jsonPath("$.male_ln_auto").value(13))
            .andExpect(jsonPath("$.female_ln_verified").value(9))
            .andExpect(jsonPath("$.female_ln_auto").value(11))

            .andExpect(jsonPath("$.male_dn_verified").value(11))
            .andExpect(jsonPath("$.male_dn_auto").value(11))
            .andExpect(jsonPath("$.female_dn_verified").value(7))
            .andExpect(jsonPath("$.female_dn_auto").value(11))

            .andExpect(jsonPath("$.total_unverified").value(5))
    }

    private fun createFullWeeklyRequest(userId: String): WeeklyDietPlanRequest {
        return WeeklyDietPlanRequest(
            userId = userId,
            mon_bf = true, mon_ln = true, mon_dn = true,
            tue_bf = true, tue_ln = true, tue_dn = true,
            wed_bf = true, wed_ln = true, wed_dn = true,
            thu_bf = true, thu_ln = true, thu_dn = true,
            fri_bf = true, fri_ln = true, fri_dn = true,
            sat_bf = true, sat_ln = true, sat_dn = true,
            sun_bf = true, sun_ln = true, sun_dn = true
        )
    }
}