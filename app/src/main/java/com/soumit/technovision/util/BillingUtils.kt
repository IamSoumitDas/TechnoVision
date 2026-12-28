package com.soumit.technovision.util

import com.soumit.technovision.data.model.StudentModel
import com.soumit.technovision.data.model.StudentStatus
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

data class SessionDuesSummary(
    val billableMonths: Int,
    val expectedSessionFee: Long,
    val paidInSession: Long,
    val currentSessionDue: Long,
    val previousSessionDue: Long,
    val totalDue: Long
)

object BillingUtils {
    const val MAX_SESSION_BILLABLE_MONTHS = 11
    private val DATE_SEPARATOR_REGEX = Regex("[/\\-]")

    /**
     * Normalizes non-ASCII numerals (e.g. Eastern Arabic, Devanagari, Bengali) to standard ASCII 0-9 digits.
     */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(ch)
            } else if (Character.isDigit(ch)) {
                val num = Character.getNumericValue(ch)
                if (num in 0..9) sb.append(num) else sb.append(ch)
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Calculates billable months due and expected total fees.
     * Rule:
     * - Admitted <= 20th counts the current month as start; > 20th shifts start to next month.
     * - Subtracts 1 month to match your exact billing requirement.
     */
    fun calculateBillingMonths(
        admissionDateStr: String,
        installment: Long,
        currentYear: Int = -1,
        currentMonth: Int = -1
    ): Pair<Int, Long> {
        if (admissionDateStr.isBlank()) return Pair(0, 0L)

        try {
            val normalized = normalizeDigits(admissionDateStr.trim())
            val parts = normalized.split(DATE_SEPARATOR_REGEX)
            if (parts.size == 3) {
                val day: Int
                val admissionMonth: Int
                var admissionYear: Int

                if (parts[0].length == 4) {
                    // Format: YYYY-MM-DD or YYYY/MM/DD
                    admissionYear = parts[0].toInt()
                    admissionMonth = parts[1].toInt()
                    day = parts[2].toInt()
                } else {
                    // Format: DD-MM-YYYY or DD/MM/YYYY
                    day = parts[0].toInt()
                    admissionMonth = parts[1].toInt()
                    admissionYear = parts[2].toInt()
                }

                // Expand 2-digit years (e.g., 26 -> 2026)
                if (admissionYear in 0..99) {
                    admissionYear += 2000
                }

                if (admissionMonth !in 1..12 || day !in 1..31 || admissionYear < 1900) {
                    return Pair(0, 0L)
                }
                try {
                    java.time.LocalDate.of(admissionYear, admissionMonth, day)
                } catch (_: java.time.DateTimeException) {
                    return Pair(0, 0L)
                }

                val curYear: Int
                val curMonth: Int
                if (currentYear > 0 && currentMonth in 1..12) {
                    curYear = currentYear
                    curMonth = currentMonth
                } else {
                    val calendar = Calendar.getInstance()
                    curYear = calendar.get(Calendar.YEAR)
                    curMonth = calendar.get(Calendar.MONTH) + 1 // 1-based index
                }

                // Determine start month index based on <= 20th rule
                var startMonthIndex = admissionYear * 12 + admissionMonth
                if (day > 20) {
                    startMonthIndex += 1 // Shift start to next month if admitted after 20th
                }

                val currentMonthIndex = curYear * 12 + curMonth
                val rawMonthsElapsed = (currentMonthIndex - startMonthIndex) + 1

                // Apply the -1 adjustment rule
                val adjustedMonths = rawMonthsElapsed - 1

                val validMonths = if (adjustedMonths > 0) adjustedMonths else 0
                return Pair(validMonths, validMonths * installment)
            }
        } catch (_: Exception) {
        }
        return Pair(0, 0L)
    }

    /**
     * Parses a date string (YYYY-MM-DD or DD-MM-YYYY) into (year, month), or null if invalid.
     */
    fun parseYearMonth(dateStr: String): Pair<Int, Int>? {
        if (dateStr.isBlank()) return null
        return try {
            val parts = normalizeDigits(dateStr.trim()).split(DATE_SEPARATOR_REGEX)
            if (parts.size != 3) return null
            val year: Int
            val month: Int
            val day: Int
            if (parts[0].length == 4) {
                year = parts[0].toInt()
                month = parts[1].toInt()
                day = parts[2].toInt()
            } else {
                day = parts[0].toInt()
                month = parts[1].toInt()
                year = parts[2].toInt().let { if (it in 0..99) it + 2000 else it }
            }
            if (month in 1..12 && year >= 1900) {
                java.time.LocalDate.of(year, month, day)
                Pair(year, month)
            } else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Calculates session dues with a configurable billable-month cap (default 12),
     * freezing billing at dropoutDate/sessionEndDate (or halting new accrual if terminal with no date),
     * and including carried-forward arrears (allowing overpayments to offset arrears).
     */
    fun calculateSessionDues(
        student: StudentModel,
        currentYear: Int = -1,
        currentMonth: Int = -1,
        maxBillableMonths: Int = 12
    ): SessionDuesSummary {
        val isTerminal = student.status == StudentStatus.DROPPED_OUT.name ||
            student.status == StudentStatus.COMPLETED.name
        val endDateOverride = when (student.status) {
            StudentStatus.DROPPED_OUT.name -> parseYearMonth(student.dropoutDate)
            StudentStatus.COMPLETED.name -> parseYearMonth(student.sessionEndDate)
            else -> null
        }
        val statusDateFallback = if (isTerminal && student.statusUpdatedAt > 0L) {
            val cal = Calendar.getInstance().apply { timeInMillis = student.statusUpdatedAt }
            Pair(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        } else {
            null
        }
        val effectiveEndDate = endDateOverride ?: statusDateFallback
        val effectiveYear = effectiveEndDate?.first ?: currentYear
        val effectiveMonth = effectiveEndDate?.second ?: currentMonth

        val paidInSession = if (student.currentSessionPaid > 0L || student.sessionYear.isNotBlank()) {
            student.currentSessionPaid
        } else {
            student.totalPaid
        }

        if (isTerminal && effectiveEndDate == null) {
            return SessionDuesSummary(
                billableMonths = 0,
                expectedSessionFee = 0L,
                paidInSession = paidInSession,
                currentSessionDue = 0L,
                previousSessionDue = student.previousSessionDue,
                totalDue = (student.previousSessionDue - paidInSession).coerceAtLeast(0L)
            )
        }

        val (rawMonths, _) = calculateBillingMonths(
            admissionDateStr = student.sessionStartDate.ifBlank { student.admissionDate },
            installment = student.monthlyInstallment,
            currentYear = effectiveYear,
            currentMonth = effectiveMonth
        )
        val billableMonths = min(rawMonths, maxBillableMonths)
        val expectedSessionFee = billableMonths * student.monthlyInstallment
        val currentDue = max(0L, expectedSessionFee - paidInSession)
        val totalDue = max(0L, expectedSessionFee - paidInSession + student.previousSessionDue)
        return SessionDuesSummary(
            billableMonths = billableMonths,
            expectedSessionFee = expectedSessionFee,
            paidInSession = paidInSession,
            currentSessionDue = currentDue,
            previousSessionDue = student.previousSessionDue,
            totalDue = totalDue
        )
    }
}
