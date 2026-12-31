package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.model.Company
import com.example.data.model.CompanyRole
import com.example.data.model.OperatingMode
import com.example.data.model.Product
import com.example.data.model.TaxRegime
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingWizardScreen
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.DonutRingCard
import com.example.ui.components.DonutSegment
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.WorkspaceTopBar
import com.example.ui.executive.ProductFormDialog
import com.example.ui.executive.QuickSaleDialog
import com.example.ui.theme.CompanyOSTheme
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Orange500
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiSmokeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun heroBannerAndChartsRenderWithoutCrashing() {
        composeRule.setContent {
            CompanyOSTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Column {
                    WorkspaceTopBar(
                        companyName = "Test Store",
                        role = CompanyRole.OWNER,
                        unreadAlerts = 2,
                        onOpenSwitcher = {},
                        onOpenAlerts = {}
                    )
                    HeroBannerCard(
                        title = "Welcome back!",
                        subtitle = "Test Store · General Store / Counter POS",
                        imageRes = R.drawable.img_dashboard_skyline_hero_1798711070020,
                        badgeLabel = "LIVE"
                    )
                    DonutRingCard(
                        title = "Inventory Overview",
                        centerHeadline = "100%",
                        centerSublabel = "Stock Healthy",
                        segments = listOf(
                            DonutSegment("In Stock", "5", 5f, Emerald500),
                            DonutSegment("Low", "1", 1f, Orange500)
                        )
                    )
                }
            }
        }
        composeRule.onNodeWithText("Welcome back!").assertExists()
        composeRule.onNodeWithText("Inventory Overview").assertExists()
    }

    @Test
    fun authScreenRendersWithoutCrashing() {
        composeRule.setContent {
            CompanyOSTheme(darkTheme = false) {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.onNodeWithText("CompanyOS").assertExists()
        composeRule.onNodeWithText("Continue with Google").assertExists()
    }

    @Test
    fun onboardingWizardRendersWithoutCrashing() {
        composeRule.setContent {
            CompanyOSTheme(darkTheme = false) {
                OnboardingWizardScreen(
                    defaultEmail = "owner@test.com",
                    canCancel = false,
                    isBusy = false,
                    onCancel = {},
                    onCreate = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.onNodeWithText("Set Up Your Company").assertExists()
    }

    @Test
    fun quickSaleDialogRendersInDarkModeWithoutCrashing() {
        val sampleCompany = Company(
            id = "co_1",
            name = "Apex Medical",
            operatingMode = OperatingMode.RETAIL_POS.name,
            currencyCode = "INR",
            currencySymbol = "₹",
            taxRegime = TaxRegime.GST.name,
            defaultTaxRateBps = 1200L
        )
        val sampleProducts = listOf(
            Product(id = "p1", name = "Paracetamol 500mg", sku = "MED-01", stockQuantity = 40L, sellingPriceMinor = 3500L, taxRateBps = 1200L, status = "ACTIVE")
        )
        composeRule.setContent {
            CompanyOSTheme(darkTheme = true) {
                QuickSaleDialog(
                    company = sampleCompany,
                    products = sampleProducts,
                    onCompleteSale = { _, _, _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Quick Sale (Walk-in)").assertExists()
    }

    @Test
    fun onboardingErrorBannerAndDarkModeRender() {
        composeRule.setContent {
            CompanyOSTheme(darkTheme = true) {
                OnboardingWizardScreen(
                    defaultEmail = "owner@test.com",
                    canCancel = false,
                    isBusy = false,
                    errorMessage = "Unable to load workspaces",
                    onRetry = {},
                    onSignOut = {},
                    onCancel = {},
                    onCreate = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.onNodeWithText("Unable to load workspaces").assertExists()
        composeRule.onNodeWithText("Retry").assertExists()
        composeRule.onNodeWithText("Sign out").assertExists()
    }

    @Test
    fun productFormShowsScanButtonOnlyWhenBarcodeEnabled() {
        composeRule.setContent {
            CompanyOSTheme(darkTheme = false) {
                ProductFormDialog(
                    initial = null,
                    barcodeEnabled = true,
                    onScanSku = {},
                    onSave = { _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("scan_sku_button").assertExists()
        composeRule.onNodeWithText("SKU / Barcode *").assertExists()
    }

    @Test
    fun productFormHidesScanButtonForServiceBusinesses() {
        composeRule.setContent {
            CompanyOSTheme(darkTheme = false) {
                ProductFormDialog(
                    initial = null,
                    barcodeEnabled = false,
                    onScanSku = {},
                    onSave = { _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("scan_sku_button").assertDoesNotExist()
        composeRule.onNodeWithText("SKU / Code *").assertExists()
    }

    @Test
    fun barcodeScannerManualEntryEmitsNormalizedBarcode() {
        var scanned: String? = null
        composeRule.setContent {
            CompanyOSTheme(darkTheme = true) {
                BarcodeScannerDialog(
                    onBarcodeScanned = { scanned = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("manual_barcode_input").performTextInput(" 890123 ab ")
        composeRule.onNodeWithTag("manual_barcode_submit").performClick()
        assertEquals("890123AB", scanned)
    }
}
