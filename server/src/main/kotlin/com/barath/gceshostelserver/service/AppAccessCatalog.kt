package com.barath.gceshostelserver.service

import com.barath.common.dto.AppAccessCatalogDTO
import com.barath.common.dto.AppDefinitionDTO
import com.barath.common.dto.AppRoleDefinitionDTO
import com.barath.common.dto.StaffAppRoleDTO
import com.barath.common.exception.ValidationException

/**
 * The responsibilities each hostel application understands, and the scope
 * each one needs. This mirrors what the Outpass and MessReduction services
 * actually enforce (see their auth code); the V60 CHECK constraint lists the
 * same app/role pairs.
 *
 * Which person holds which responsibility is data (staff_app_roles), managed
 * from GCESOffice; only the *kinds* of responsibility are defined here.
 */
object AppAccessCatalog {

    const val OUTPASS = "OUTPASS"
    const val MESS_REDUCTION = "MESS_REDUCTION"

    private const val REQUIRED = "REQUIRED"
    private const val NONE = "NONE"

    val catalog: AppAccessCatalogDTO = AppAccessCatalogDTO(
        apps = listOf(
            AppDefinitionDTO(
                app = OUTPASS,
                label = "Kaveri Outpass",
                description = "Out-pass requests, parent verification and gate QR passes for the Kaveri girls hostel.",
                roles = listOf(
                    AppRoleDefinitionDTO(
                        role = "FACULTY_ADVISOR", label = "Faculty Advisor",
                        description = "First approval of out-pass requests from students of one department and year.",
                        gender = NONE, department = REQUIRED, year = REQUIRED, years = listOf(1, 2, 3, 4)
                    ),
                    AppRoleDefinitionDTO(
                        role = "WARDEN", label = "Warden",
                        description = "Approves out-passes, scans gate passes and posts hostel updates for one year or all years.",
                        gender = NONE, department = NONE, year = REQUIRED, years = listOf(0, 1, 2, 3, 4)
                    ),
                    AppRoleDefinitionDTO(
                        role = "CONTROLLER", label = "Parent Call Controller",
                        description = "Confirms each approved out-pass with the parent by phone before the gate pass is issued.",
                        gender = NONE, department = NONE, year = NONE
                    ),
                    AppRoleDefinitionDTO(
                        role = "ADMIN", label = "Outpass Administrator",
                        description = "Read access to every out-pass, reports and analytics.",
                        gender = NONE, department = NONE, year = NONE
                    )
                )
            ),
            AppDefinitionDTO(
                app = MESS_REDUCTION,
                label = "Mess Reduction",
                description = "Mess fee reduction requests: deputy warden, warden and office approval.",
                roles = listOf(
                    AppRoleDefinitionDTO(
                        role = "DEPUTY_WARDEN", label = "Deputy Warden",
                        description = "First review of requests from one hostel (boys or girls) and one year.",
                        gender = REQUIRED, department = NONE, year = REQUIRED, years = listOf(1, 2, 3, 4),
                        multipleScopes = true
                    ),
                    AppRoleDefinitionDTO(
                        role = "WARDEN", label = "Warden",
                        description = "Second review of requests for one year or all years.",
                        gender = NONE, department = NONE, year = REQUIRED, years = listOf(0, 1, 2, 3, 4),
                        multipleScopes = true
                    ),
                    AppRoleDefinitionDTO(
                        role = "OFFICE", label = "Hostel Office",
                        description = "Final processing of approved requests and mess billing reports.",
                        gender = NONE, department = NONE, year = NONE
                    ),
                    AppRoleDefinitionDTO(
                        role = "ADMIN", label = "Mess Reduction Administrator",
                        description = "Students, departments, submission limits and system settings.",
                        gender = NONE, department = NONE, year = NONE
                    )
                )
            )
        )
    )

    fun definition(app: String, role: String): AppRoleDefinitionDTO? =
        catalog.apps.firstOrNull { it.app == app }?.roles?.firstOrNull { it.role == role }

    /**
     * Validates and normalises a requested set of responsibilities.
     * Scope fields a role does not use are dropped; required ones must be present.
     *
     * @param resolveDepartment maps a department code to its canonical code in the
     *        central departments table, or null if it does not exist.
     */
    fun normalize(requested: List<StaffAppRoleDTO>, resolveDepartment: (String) -> String?): List<StaffAppRoleDTO> {
        val result = mutableListOf<StaffAppRoleDTO>()
        for (raw in requested) {
            val app = raw.app.trim().uppercase()
            val role = raw.role.trim().uppercase()
            val appDef = catalog.apps.firstOrNull { it.app == app }
                ?: throw ValidationException("Unknown application '${raw.app}'")
            val def = appDef.roles.firstOrNull { it.role == role }
                ?: throw ValidationException("Unknown ${appDef.label} role '${raw.role}'")

            val gender = if (def.gender == REQUIRED) {
                val g = raw.gender?.trim()?.uppercase()
                if (g != "MALE" && g != "FEMALE") {
                    throw ValidationException("${appDef.label} ${def.label} needs a hostel (Boys or Girls)")
                }
                g
            } else null

            val year = if (def.year == REQUIRED) {
                val y = raw.year ?: throw ValidationException("${appDef.label} ${def.label} needs a year")
                if (y !in def.years) {
                    throw ValidationException("${appDef.label} ${def.label}: year $y is not allowed")
                }
                y
            } else null

            val department = if (def.department == REQUIRED) {
                val d = raw.department?.trim()
                if (d.isNullOrBlank()) {
                    throw ValidationException("${appDef.label} ${def.label} needs a department")
                }
                resolveDepartment(d) ?: throw ValidationException("Department '$d' does not exist")
            } else null

            val normalized = StaffAppRoleDTO(app = app, role = role, gender = gender, year = year, department = department)
            if (normalized in result) continue

            if (!def.multipleScopes && result.any { it.app == app && it.role == role }) {
                throw ValidationException("${appDef.label} ${def.label} can be assigned only once per person")
            }
            result += normalized
        }
        return result
    }
}
