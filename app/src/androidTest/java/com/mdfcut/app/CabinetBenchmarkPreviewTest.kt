package com.mdfcut.app

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class CabinetBenchmarkPreviewTest {
    @get:Rule
    val composeRule = createComposeRule()

    private data class Job(
        val key: String,
        val title: String,
        val parts: List<Part>
    )

    @Test
    fun renderFirstSheetOfEachTenMetreCabinetPlan() {
        val jobs = listOf(
            Job(
                "base",
                "کابینت زمینی ۱۰ متر",
                listOf(
                    Part(720_000_560L, "پهلو زمینی", 720, 560, 28, true, material = "MDF", thicknessMm = 18),
                    Part(564_000_560L, "کف و سقف ۶۰۰", 564, 560, 12, true, material = "MDF", thicknessMm = 18),
                    Part(664_000_560L, "کف و سقف ۷۰۰", 664, 560, 12, true, material = "MDF", thicknessMm = 18),
                    Part(764_000_560L, "کف و سقف ۸۰۰", 764, 560, 18, true, material = "MDF", thicknessMm = 18)
                )
            ),
            Job(
                "upper",
                "کابینت هوایی ۱۰ متر",
                listOf(
                    Part(1100_000_330L, "پهلو هوایی", 1100, 330, 28, true, material = "MDF", thicknessMm = 18),
                    Part(564_000_330L, "کف و سقف ۶۰۰", 564, 330, 12, true, material = "MDF", thicknessMm = 18),
                    Part(664_000_330L, "کف و سقف ۷۰۰", 664, 330, 12, true, material = "MDF", thicknessMm = 18),
                    Part(764_000_330L, "کف و سقف ۸۰۰", 764, 330, 18, true, material = "MDF", thicknessMm = 18)
                )
            ),
            Job(
                "wardrobe",
                "کمد دیواری ۱۰ متر",
                listOf(
                    Part(2400_000_580L, "پهلو کمد", 2400, 580, 20, true, material = "MDF", thicknessMm = 18),
                    Part(2364_000_580L, "جداکننده کمد", 2364, 580, 10, true, material = "MDF", thicknessMm = 18),
                    Part(964_000_580L, "کف و سقف کمد", 964, 580, 20, true, material = "MDF", thicknessMm = 18),
                    Part(473_000_580L, "طبقه کمد", 473, 580, 40, true, material = "MDF", thicknessMm = 18)
                )
            )
        )

        val inventory = (1..20).map { index ->
            StoredOffcut(
                id = "cabinet-preview-stock-" + index,
                widthMm = 2100,
                heightMm = 2800,
                material = "MDF",
                thicknessMm = 18,
                grainDirection = "UNKNOWN",
                enabled = true,
                label = "280 x 210 cm"
            )
        }

        val plans = jobs.map { job ->
            val result = optimizeFromInventory(
                inventory = inventory.mapIndexed { index, sheet ->
                    sheet.copy(id = job.key + "-sheet-" + (index + 1))
                },
                parts = job.parts,
                kerfMm = 3,
                onlyOneSheet = false,
                optimizationPriority = 0,
                cuttingOptions = CuttingOptions(
                    cutOrientationPreference = 0,
                    optimizationPriority = 0
                ),
                considerMaterials = false,
                considerGrainDirection = false,
                considerThickness = false
            )
            assertTrue(job.key + " must place at least one panel", result.sheets.isNotEmpty())
            assertTrue(job.key + " must place all defined panels", result.unplaced.isEmpty())
            job to result.sheets.first()
        }

        val currentSheet = androidx.compose.runtime.mutableStateOf(plans.first().second)
        val currentTitle = androidx.compose.runtime.mutableStateOf(plans.first().first.title)

        composeRule.setContent {
            MaterialTheme {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White)
                ) {
                    Text(currentTitle.value)
                    SheetPreview(
                        sheet = currentSheet.value,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        showLabels = true,
                        unitSystem = MeasurementUnits.CM,
                        decimalPlaces = 1,
                        showDimensions = true,
                        filledPanels = true,
                        showCutOrder = false,
                        showBandingMarkers = true,
                        allowFullScreen = false
                    )
                }
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputDirectory = File(
            requireNotNull(context.getExternalFilesDir(null)) {
                "App-specific external storage is unavailable."
            },
            "cabinet-benchmarks"
        )
        assertTrue("Could not create benchmark image directory", outputDirectory.mkdirs() || outputDirectory.isDirectory)

        plans.forEach { (job, sheet) ->
            composeRule.runOnIdle {
                currentSheet.value = sheet
                currentTitle.value = job.title + " — ورق " + sheet.index
            }
            composeRule.waitForIdle()
            val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
            assertTrue(job.key + " screenshot must have usable width", bitmap.width > 300)
            assertTrue(job.key + " screenshot must have usable height", bitmap.height > 300)
            val file = File(outputDirectory, "mdfcut-" + job.key + "-first-sheet.png")
            FileOutputStream(file).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "Could not encode " + job.key + " screenshot"
                }
            }
            assertTrue(job.key + " screenshot file is empty", file.length() > 1000)
            println(
                "MDFCUT_CABINET_PREVIEW key=" + job.key +
                    " file=" + file.absolutePath +
                    " bytes=" + file.length() +
                    " panels=" + sheet.placements.size +
                    " cuts=" + sheet.cutSteps.size
            )
        }
    }
}
