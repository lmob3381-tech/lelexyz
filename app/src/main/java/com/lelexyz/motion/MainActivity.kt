package com.lelexyz.motion

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lelexyz.motion.ui.screens.EditorScreen
import com.lelexyz.motion.ui.screens.HomeScreen
import com.lelexyz.motion.ui.theme.LeleMotionTheme
import com.lelexyz.motion.ui.viewmodel.EditorViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.importXmlFromUri(this, uri)
            }
        }

        setContent {
            LeleMotionTheme {
                val context = LocalContext.current
                val state by viewModel.uiState.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                val xmlImportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.importXmlFromUri(context, uri)
                    }
                }

                val xmlExportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/xml")
                ) { uri ->
                    if (uri != null) {
                        viewModel.exportXmlToUri(context, uri)
                    }
                }

                val imagePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.addImageLayerFromUri(context, uri)
                    }
                }

                LaunchedEffect(state.statusBanner) {
                    val msg = state.statusBanner
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearStatus()
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (state.activeProject == null) {
                            HomeScreen(
                                onNewProject = { w, h -> viewModel.createNewProject("Proyek Baru", w, h) },
                                onImportXmlClick = {
                                    xmlImportLauncher.launch(arrayOf("text/xml", "application/xml", "*/*"))
                                },
                                onOpenSample = { idx -> viewModel.openSamplePreset(idx) }
                            )
                        } else {
                            EditorScreen(
                                state = state,
                                onBack = { viewModel.closeProject() },
                                onTogglePlay = { viewModel.togglePlay() },
                                onSeek = { viewModel.seekTo(it) },
                                onSelectLayer = { viewModel.selectLayer(it) },
                                onAddShape = { viewModel.addShapeLayer(it) },
                                onAddText = { viewModel.addTextLayer("Teks Baru") },
                                onAddImage = { imagePickerLauncher.launch(arrayOf("image/*")) },
                                onDeleteLayer = { viewModel.deleteSelectedLayer() },
                                onUpdateText = { newText ->
                                    viewModel.updateSelectedLayer { it.copy(text = newText) }
                                },
                                onAddKeyframe = { dx, dy, s, r ->
                                    viewModel.addKeyframeAtPlayhead(dx, dy, s, r)
                                },
                                onToggleEffect = { viewModel.toggleEffect(it) },
                                onExportMp4 = { w, h -> viewModel.exportVideo(context, w, h) },
                                onExportXml = {
                                    val title = state.activeProject?.title?.replace(" ", "_") ?: "preset"
                                    xmlExportLauncher.launch("${title}.xml")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
