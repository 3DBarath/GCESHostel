package com.barath.gceshostel.domain.model

/**
 * Hostel admission and exit details sent with student add/remove requests.
 * The server records them on the student's hostel stay and billing uses the
 * dates. Both are optional: when left empty, the hostel office is asked to
 * fill them in before the month's mess bill can be finalized (dates are never guessed).
 * Dates are ISO yyyy-MM-dd; codes are the server's AdmissionCategory / ExitReason names.
 */
data class AdmissionInput(val category: String? = null, val joinedOn: String? = null, val note: String? = null)

data class ExitInput(val reason: String? = null, val lastDay: String? = null, val note: String? = null)
