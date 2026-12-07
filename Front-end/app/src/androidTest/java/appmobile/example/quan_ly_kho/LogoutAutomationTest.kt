
package appmobile.example.quan_ly_kho

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LogoutAutomationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    // =====================================================
    // TEST DATA: 3 TÀI KHOẢN ĐẠI DIỆN 3 VAI TRÒ
    // =====================================================

    companion object {
        const val ADMIN_EMAIL = "thuy.tran@megamart.vn"
        const val MANAGER_EMAIL = "dang.nguyen@megamart.vn"
        const val STAFF_PHONE = "0911222333"

        const val TEST_PASSWORD = "123"
        const val TIMEOUT = 20000L
    }

    // =====================================================
    // HÀM HỖ TRỢ
    // =====================================================

    // Kiểm tra nội dung xuất hiện trên giao diện Compose
    private fun hasText(text: String): Boolean {
        return composeTestRule
            .onAllNodesWithText(
                text,
                substring = true,
                ignoreCase = true
            )
            .fetchSemanticsNodes()
            .isNotEmpty()
    }

    // Chờ nội dung xuất hiện
    private fun waitForText(text: String) {
        composeTestRule.waitUntil(timeoutMillis = TIMEOUT) {
            hasText(text)
        }
    }

    // Chuẩn bị màn hình Login
    private fun prepareLoginScreen() {

        composeTestRule.waitUntil(timeoutMillis = TIMEOUT) {
            hasText("Số điện thoại / Email") ||
                    hasText("Cài đặt")
        }

        // Nếu đang ở Login thì tiếp tục
        if (hasText("Số điện thoại / Email")) {
            return
        }

        // Nếu còn phiên đăng nhập thì đăng xuất trước
        openSettings()
        logout()
    }

    // Đăng nhập bằng Email hoặc số điện thoại
    private fun login(identifier: String) {

        prepareLoginScreen()

        // Nhập Email hoặc số điện thoại
        val emailField = composeTestRule
            .onNodeWithText("Số điện thoại / Email")

        emailField.performTextClearance()
        emailField.performTextInput(identifier)

        // Nhập mật khẩu
        val passwordField = composeTestRule
            .onNodeWithText("Mật khẩu")

        passwordField.performTextClearance()
        passwordField.performTextInput(TEST_PASSWORD)

        // Nhấn Đăng nhập
        composeTestRule
            .onNodeWithText("ĐĂNG NHẬP")
            .performClick()

        // Chờ đăng nhập thành công
        waitForText("Cài đặt")
    }

    // Mở màn hình Cài đặt
    private fun openSettings() {

        waitForText("Cài đặt")

        composeTestRule
            .onNodeWithText("Cài đặt")
            .performClick()

        waitForText("Tài khoản người dùng")
    }

    // Thực hiện đăng xuất
    private fun logout() {

        composeTestRule
            .onNodeWithText("Đăng xuất")
            .performClick()

        waitForText("ĐĂNG NHẬP")

        composeTestRule
            .onNodeWithText("Số điện thoại / Email")
            .assertExists()
    }

    // Kiểm tra màn hình Login
    private fun verifyLoginScreen() {

        composeTestRule
            .onNodeWithText("Số điện thoại / Email")
            .assertExists()

        composeTestRule
            .onNodeWithText("ĐĂNG NHẬP")
            .assertExists()

        composeTestRule
            .onNodeWithText("Tài khoản người dùng")
            .assertDoesNotExist()

        composeTestRule
            .onNodeWithText("Đăng xuất")
            .assertDoesNotExist()
    }

    // Kiểm tra đăng xuất thành công theo từng tài khoản
    private fun verifyLogoutForAccount(identifier: String) {

        login(identifier)
        openSettings()
        logout()
        verifyLoginScreen()
    }

    // =====================================================
    // UI AUTOMATOR: KIỂM TRA BACK SAU ĐĂNG XUẤT
    // =====================================================

    private fun verifyBackAfterLogout(identifier: String) {

        // 1. Đăng nhập
        login(identifier)

        // 2. Mở Cài đặt
        openSettings()

        // 3. Đăng xuất
        logout()

        // 4. Khởi tạo UI Automator
        val instrumentation =
            InstrumentationRegistry.getInstrumentation()

        val device = UiDevice.getInstance(instrumentation)

        val appPackage =
            instrumentation.targetContext.packageName

        // 5. Chờ giao diện ổn định
        device.waitForIdle()

        // 6. Nhấn nút Back thực tế của Android
        device.pressBack()

        device.waitForIdle()

        // 7. Kiểm tra màn hình Login
        val loginVisible = device.wait(
            Until.hasObject(By.text("ĐĂNG NHẬP")),
            3000L
        )

        // 8. Kiểm tra không hiển thị màn hình được bảo vệ
        val protectedScreenVisible =
            device.findObject(
                By.text("Tài khoản người dùng")
            ) != null ||
                    device.findObject(
                        By.text("Đăng xuất")
                    ) != null

        assertFalse(
            "Sau đăng xuất, không được truy cập màn hình tài khoản",
            protectedScreenVisible
        )

        // 9. Nếu Login không còn hiển thị,
        // ứng dụng phải rời khỏi foreground
        val currentPackage = device.currentPackageName

        assertTrue(
            "Sau Back, ứng dụng phải ở Login hoặc đã rời khỏi foreground",
            loginVisible || currentPackage != appPackage
        )
    }

    // =====================================================
    // KIỂM TRA SESSION SAU KHI TẠO LẠI ACTIVITY
    // =====================================================

    private fun verifySessionAfterRecreation(identifier: String) {

        // 1. Đăng nhập
        login(identifier)

        // 2. Mở Cài đặt
        openSettings()

        // 3. Đăng xuất
        logout()

        // 4. Tạo lại Activity
        composeTestRule.activityRule.scenario.recreate()

        // 5. Chờ màn hình Login xuất hiện
        waitForText("ĐĂNG NHẬP")

        // 6. Kiểm tra vẫn ở màn hình Login
        verifyLoginScreen()
    }

    // =====================================================
    // NHÓM 1: ĐĂNG XUẤT THÀNH CÔNG - 3 VAI TRÒ
    // =====================================================

    // AT_US103_001: Admin
    @Test
    fun testLogoutAdmin() {
        verifyLogoutForAccount(ADMIN_EMAIL)
    }

    // AT_US103_002: Manager
    @Test
    fun testLogoutManager() {
        verifyLogoutForAccount(MANAGER_EMAIL)
    }

    // AT_US103_003: Staff
    @Test
    fun testLogoutStaff() {
        verifyLogoutForAccount(STAFF_PHONE)
    }

    // =====================================================
    // NHÓM 2: KIỂM TRA BACK SAU ĐĂNG XUẤT
    // =====================================================

    // AT_US103_004: Admin
    @Test
    fun testBackAfterLogoutAdmin() {
        verifyBackAfterLogout(ADMIN_EMAIL)
    }

    // AT_US103_005: Manager
    @Test
    fun testBackAfterLogoutManager() {
        verifyBackAfterLogout(MANAGER_EMAIL)
    }

    // AT_US103_006: Staff
    @Test
    fun testBackAfterLogoutStaff() {
        verifyBackAfterLogout(STAFF_PHONE)
    }

    // =====================================================
    // NHÓM 3: KIỂM TRA SESSION SAU KHI TẠO LẠI ACTIVITY
    // =====================================================

    // AT_US103_007: Admin
    @Test
    fun testSessionRecreationAdmin() {
        verifySessionAfterRecreation(ADMIN_EMAIL)
    }

    // AT_US103_008: Manager
    @Test
    fun testSessionRecreationManager() {
        verifySessionAfterRecreation(MANAGER_EMAIL)
    }

    // AT_US103_009: Staff
    @Test
    fun testSessionRecreationStaff() {
        verifySessionAfterRecreation(STAFF_PHONE)
    }
}
