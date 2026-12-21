package com.soumit.technovision.data.model

data class EnquiryModel(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val courseOrClass: String = "",
    val status: String = "New",
    val leadSource: String = "Walk-in",
    val nextFollowUpDate: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val convertedStudentId: String? = null,
    val folderName: String = ""
) {
    val isNamePending: Boolean
        get() = name.isBlank() || name.equals("New Enquiry", ignoreCase = true) || name.equals("Unknown", ignoreCase = true)

    val displayName: String
        get() = if (isNamePending) phone else name

    val resolvedFolderName: String
        get() = folderName.trim().ifBlank { DEFAULT_FOLDER_NAME }

    companion object {
        const val DEFAULT_FOLDER_NAME = "General"

        val STATUS_OPTIONS = listOf(
            "New",
            "Contacted",
            "Visiting/Demo",
            "Interested",
            "Admitted",
            "Closed",
            "Do Not Call"
        )

        val SOURCE_OPTIONS = listOf(
            "Management",
            "Walk-in",
            "Phone Call",
            "Student Referral",
            "Banner / Poster",
            "Social Media",
            "Other"
        )

        val SCHOOL_CLASSES = listOf(
            "Class 1", "Class 2", "Class 3", "Class 4",
            "Class 5", "Class 6", "Class 7", "Class 8",
            "Class 9", "Class 10", "Class 11", "Class 12"
        )
    }
}

data class CallLogModel(
    val id: String = "",
    val enquiryId: String = "",
    val enquiryName: String = "",
    val phone: String = "",
    val callType: String = "Outgoing",
    val outcome: String = "Answered",
    val notes: String = "",
    val callerStaffName: String = "",
    val callerStaffId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    companion object {
        val CALL_TYPES = listOf("Outgoing", "Incoming", "Missed")
        val OUTCOMES = listOf(
            "Answered",
            "No Answer",
            "Callback Requested",
            "Admission Query",
            "Visiting Center",
            "Not Interested",
            "Other"
        )
    }
}
