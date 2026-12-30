package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.AuthorizedEmail
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.repository.DrivePermissionPlanner
import com.example.data.repository.GoogleDriveRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrivePermissionPlannerTest {
    private val ownerEmail = "jafarmahmd1998@gmail.com"
    private val supervisor = UserAccount(
        uid = "u_sup",
        email = ownerEmail,
        role = UserRole.GENERAL_SUPERVISOR.name,
        status = AccountStatus.APPROVED.raw
    )
    private val categoryLeader = UserAccount(
        uid = "u_cat",
        email = "cat@example.com",
        role = UserRole.CATEGORY_LEADER.name,
        status = AccountStatus.APPROVED.raw
    )
    private val g1Leader = UserAccount(
        uid = "u_l1",
        email = "leader1@example.com",
        role = UserRole.GROUP_LEADER.name,
        status = AccountStatus.APPROVED.raw,
        groupId = "liwa_al_hamd"
    )
    private val g1Admin = UserAccount(
        uid = "u_a1",
        email = "admin1@example.com",
        role = UserRole.GROUP_ADMIN.name,
        status = AccountStatus.APPROVED.raw,
        groupId = "liwa_al_hamd"
    )
    private val g2Leader = UserAccount(
        uid = "u_l2",
        email = "leader2@example.com",
        role = UserRole.GROUP_LEADER.name,
        status = AccountStatus.APPROVED.raw,
        groupId = "imam_ali"
    )
    private val pendingAdmin = UserAccount(
        uid = "u_pend",
        email = "pending@example.com",
        role = UserRole.GROUP_ADMIN.name,
        status = AccountStatus.PENDING.raw,
        groupId = "liwa_al_hamd"
    )

    private val preAuthEmails = listOf(
        AuthorizedEmail(email = "pre_admin1@example.com", role = UserRole.GROUP_ADMIN.name, groupId = "liwa_al_hamd"),
        AuthorizedEmail(email = "pre_leader1@example.com", role = UserRole.GROUP_LEADER.name, groupId = "liwa_al_hamd"),
        AuthorizedEmail(email = "pre_sup@example.com", role = UserRole.GENERAL_SUPERVISOR.name, groupId = "")
    )

    private val allUsers = listOf(supervisor, categoryLeader, g1Leader, g1Admin, g2Leader, pendingAdmin)

    @Test
    fun groupMediaFolder_includesSupervisorCategoryLeaderGroupLeaderAndGroupAdmin_onlyForOwnGroup() {
        val emails = DrivePermissionPlanner.groupMediaEmails("liwa_al_hamd", allUsers, preAuthEmails, ownerEmail)
        assertTrue("cat@example.com" in emails)
        assertTrue("leader1@example.com" in emails)
        assertTrue("admin1@example.com" in emails)
        assertTrue("pre_admin1@example.com" in emails)
        assertTrue("pre_leader1@example.com" in emails)
        assertTrue("pre_sup@example.com" in emails)
        assertTrue("jafarmahmd2022@gmail.com" in emails)

        // Owner excluded from redundant permission creation
        assertFalse(ownerEmail in emails)
        // Other group's leader excluded
        assertFalse("leader2@example.com" in emails)
        // Pending user excluded
        assertFalse("pending@example.com" in emails)
    }

    @Test
    fun groupFundFolder_excludesGroupAdmin_andOtherGroupLeader() {
        val emails = DrivePermissionPlanner.groupFundEmails("liwa_al_hamd", allUsers, preAuthEmails, ownerEmail)
        assertTrue("cat@example.com" in emails)
        assertTrue("leader1@example.com" in emails)
        assertTrue("pre_leader1@example.com" in emails)
        assertTrue("pre_sup@example.com" in emails)

        // GROUP_ADMIN strictly excluded from fund reports
        assertFalse("admin1@example.com" in emails)
        assertFalse("pre_admin1@example.com" in emails)
        assertFalse("leader2@example.com" in emails)
        assertFalse(ownerEmail in emails)
    }

    @Test
    fun backupFolder_restrictedToGeneralSupervisorsOnly() {
        val emails = DrivePermissionPlanner.backupEmails(allUsers, preAuthEmails, ownerEmail)
        assertTrue("pre_sup@example.com" in emails)
        assertTrue("jafarmahmd2022@gmail.com" in emails)

        assertFalse("cat@example.com" in emails)
        assertFalse("leader1@example.com" in emails)
        assertFalse("admin1@example.com" in emails)
        assertFalse(ownerEmail in emails)
    }

    @Test
    fun extractDriveFileId_parsesDirectAndViewerUrls() {
        assertEquals(
            "1AbCdEfGhIjKlMnOpQrStUvWx",
            GoogleDriveRepository.extractDriveFileId("https://drive.google.com/uc?export=view&id=1AbCdEfGhIjKlMnOpQrStUvWx")
        )
        assertEquals(
            "1AbCdEfGhIjKlMnOpQrStUvWx",
            GoogleDriveRepository.extractDriveFileId("https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUvWx/view")
        )
    }
}
