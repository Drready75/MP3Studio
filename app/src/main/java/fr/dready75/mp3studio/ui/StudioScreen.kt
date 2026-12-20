@file:OptIn(ExperimentalMaterial3Api::class)

package fr.dready75.mp3studio.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.dready75.mp3studio.BuildConfig
import fr.dready75.mp3studio.MainViewModel
import fr.dready75.mp3studio.domain.ConversionPlan
import fr.dready75.mp3studio.domain.MediaUrlPolicy
import fr.dready75.mp3studio.domain.UrlVerdict
import fr.dready75.mp3studio.work.JobContract
import fr.dready75.mp3studio.work.JobKind
import fr.dready75.mp3studio.work.JobStatus
import fr.dready75.mp3studio.work.JobUi
import java.util.Locale

@Composable
fun StudioScreen(viewModel: MainViewModel) {
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val bitrate by viewModel.bitrate.collectAsStateWithLifecycle()
    val importing by viewModel.isImporting.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var selectedSource by rememberSaveable { mutableIntStateOf(0) }
    var url by rememberSaveable { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importUris(uris)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, withDismissAction = true)
        }
    }

    val submitUrl: () -> Unit = {
        if (viewModel.queueLink(url)) {
            url = ""
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }
    val activeCount = jobs.count { it.isActive }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { BrandHeader() }
            item { HeroCard() }
            item {
                SourceCard(
                    selectedSource = selectedSource,
                    onSourceSelected = { selectedSource = it },
                    importing = importing,
                    onPickFiles = { filePicker.launch(arrayOf("audio/*", "video/*")) },
                    url = url,
                    onUrlChange = { url = it },
                    onUrlSubmit = submitUrl,
                    bitrate = bitrate,
                    onSelectBitrate = viewModel::selectBitrate,
                )
            }
            item { ScopeCard() }
            item { ActivityHeader(activeCount = activeCount) }
            if (jobs.isEmpty()) {
                item { EmptyActivityCard() }
            } else {
                items(items = jobs, key = { it.id }) { job ->
                    JobCard(
                        job = job,
                        onCancel = { viewModel.cancelJob(job.id) },
                        onPlay = { viewModel.playJob(job) },
                        onShare = { viewModel.shareJob(job) },
                    )
                }
            }
            item { PrivacyFooter() }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(HeroStart, HeroEnd))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = HeroWhite,
                modifier = Modifier.size(25.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "MP3 Studio",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "CONVERTISSEUR AUDIO LOCAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.25.sp,
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun HeroCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(HeroStart, HeroEnd)))
                .clip(RoundedCornerShape(30.dp)),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 50.dp, y = (-58).dp)
                    .size(178.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 38.dp, y = 44.dp)
                    .size(130.dp)
                    .clip(CircleShape)
                    .background(HeroAccent.copy(alpha = 0.11f)),
            )
            Column(modifier = Modifier.padding(24.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.10f),
                    contentColor = HeroAccent,
                ) {
                    Text(
                        text = "CONVERTISSEUR AUDIO LOCAL",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.15.sp,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Votre audio,\nen MP3.",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 38.sp,
                        lineHeight = 42.sp,
                    ),
                    color = HeroWhite,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Un fichier autorisé entre, un MP3 propre en sort. " +
                        "Tout se passe sur votre téléphone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HeroWhite.copy(alpha = 0.82f),
                    lineHeight = 21.sp,
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroFact(Icons.Rounded.Lock, "100 % local")
                    HeroFact(Icons.Rounded.HighQuality, "Jusqu'à 320 kb/s")
                }
            }
        }
    }
}

@Composable
private fun HeroFact(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = HeroAccent,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = HeroWhite.copy(alpha = 0.92f),
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SourceCard(
    selectedSource: Int,
    onSourceSelected: (Int) -> Unit,
    importing: Boolean,
    onPickFiles: () -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    onUrlSubmit: () -> Unit,
    bitrate: Int,
    onSelectBitrate: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepBadge("1")
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Choisir la source",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(16.dp))
            SourceSwitcher(selectedIndex = selectedSource, onSelect = onSourceSelected)
            Spacer(Modifier.height(16.dp))
            if (selectedSource == 0) {
                LocalImportPanel(importing = importing, onPickFiles = onPickFiles)
            } else {
                DirectLinkPanel(
                    url = url,
                    onUrlChange = onUrlChange,
                    onSubmit = onUrlSubmit,
                )
            }
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            Spacer(Modifier.height(16.dp))
            BitrateSelector(bitrate = bitrate, onSelect = onSelectBitrate)
        }
    }
}

@Composable
private fun StepBadge(label: String) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SourceSwitcher(selectedIndex: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tabs = listOf(
        "Fichier" to Icons.Rounded.FolderOpen,
        "Lien direct" to Icons.Rounded.Link,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceVariant)
            .padding(4.dp),
    ) {
        tabs.forEachIndexed { index, (label, icon) ->
            val selected = index == selectedIndex
            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) colors.surface else Color.Transparent,
                contentColor = if (selected) colors.onSurface else colors.onSurfaceVariant,
                tonalElevation = if (selected) 1.dp else 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun LocalImportPanel(importing: Boolean, onPickFiles: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.42f))
            .drawBehind {
                drawRoundRect(
                    color = colors.outlineVariant,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(10.dp.toPx(), 8.dp.toPx()),
                            0f,
                        ),
                    ),
                    cornerRadius = CornerRadius(22.dp.toPx()),
                )
            }
            .padding(horizontal = 20.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (importing) "Préparation du fichier…" else "Un ou plusieurs fichiers audio ou vidéo",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "MP4, MKV, WebM, M4A, WAV, FLAC, OGG…",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            if (importing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = colors.primary,
                    trackColor = colors.primaryContainer,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Copie locale sécurisée",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Surface(
                    onClick = onPickFiles,
                    shape = RoundedCornerShape(50),
                    color = colors.primary,
                    contentColor = colors.onPrimary,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Choisir un fichier",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Vous devez détenir les droits sur le média importé.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun DirectLinkPanel(
    url: String,
    onUrlChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val verdict = remember(url) { if (url.isBlank()) null else MediaUrlPolicy.check(url) }
    val rejected = verdict as? UrlVerdict.Rejected
    val showError = rejected != null && url.trim().length >= 8
    val canSubmit = verdict is UrlVerdict.Allowed

    OutlinedTextField(
        value = url,
        onValueChange = onUrlChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("URL HTTPS du média") },
        placeholder = {
            Text(
                text = "https://exemple.fr/mon-audio.mp3",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
        isError = showError,
        supportingText = {
            Text(
                text = if (showError) rejected?.message.orEmpty()
                else "Lien direct vers un fichier que vous pouvez convertir, pas une page de streaming.",
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 17.sp,
            )
        },
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Go,
        ),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        singleLine = false,
        maxLines = 3,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.outlineVariant,
            errorBorderColor = colors.error,
            cursorColor = colors.primary,
            focusedContainerColor = colors.surfaceVariant.copy(alpha = 0.35f),
            unfocusedContainerColor = colors.surfaceVariant.copy(alpha = 0.35f),
            errorContainerColor = colors.errorContainer.copy(alpha = 0.25f),
        ),
    )
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = onSubmit,
        enabled = canSubmit,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 18.dp),
    ) {
        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Télécharger et convertir",
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun BitrateSelector(bitrate: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "Débit MP3",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
            )
            Text(
                text = "Pour les prochaines conversions",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.Normal,
            )
        }
        Text(
            text = "$bitrate kb/s",
            style = MaterialTheme.typography.titleSmall,
            color = colors.primary,
            fontWeight = FontWeight.Bold,
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ConversionPlan.ALLOWED_BITRATES.forEach { option ->
            val selected = option == bitrate
            Surface(
                onClick = { onSelect(option) },
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) colors.primary else colors.surfaceVariant.copy(alpha = 0.55f),
                contentColor = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.65f),
                ),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = option.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopeCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.secondary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Périmètre volontairement limité",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pas de contournement DRM ni d'extraction YouTube, Spotify ou SoundCloud. " +
                        "Pour ces services, importez uniquement un fichier téléchargé avec l'accord " +
                        "de l'auteur ou que vous possédez.",
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun ActivityHeader(activeCount: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "Activité",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
            )
            Text(
                text = "Vos conversions récentes",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (activeCount > 0) {
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
            ) {
                Text(
                    text = "$activeCount en cours",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private data class JobVisuals(
    val icon: ImageVector,
    val tint: Color,
    val container: Color,
    val label: String,
)

@Composable
private fun jobVisuals(job: JobUi): JobVisuals {
    val colors = MaterialTheme.colorScheme
    return when (job.status) {
        JobStatus.DONE -> JobVisuals(
            Icons.Rounded.CheckCircle,
            colors.primary,
            colors.primaryContainer,
            "Terminé",
        )

        JobStatus.FAILED -> JobVisuals(
            Icons.Rounded.ErrorOutline,
            colors.error,
            colors.errorContainer,
            "Échec",
        )

        JobStatus.CANCELLED -> JobVisuals(
            Icons.Rounded.Block,
            colors.onSurfaceVariant,
            colors.surfaceVariant,
            "Annulé",
        )

        JobStatus.QUEUED -> JobVisuals(
            Icons.Rounded.HourglassTop,
            colors.onSurfaceVariant,
            colors.surfaceVariant,
            "En attente",
        )

        JobStatus.RUNNING -> when (job.phase) {
            JobContract.PHASE_DOWNLOADING -> JobVisuals(
                Icons.Rounded.Download,
                colors.onSecondaryContainer,
                colors.secondaryContainer,
                "Téléchargement",
            )

            JobContract.PHASE_CONVERTING -> JobVisuals(
                Icons.Rounded.GraphicEq,
                colors.onSecondaryContainer,
                colors.secondaryContainer,
                "Encodage MP3",
            )

            JobContract.PHASE_SAVING -> JobVisuals(
                Icons.Rounded.SaveAlt,
                colors.onSecondaryContainer,
                colors.secondaryContainer,
                "Enregistrement",
            )

            else -> JobVisuals(
                Icons.Rounded.Sync,
                colors.onSecondaryContainer,
                colors.secondaryContainer,
                "En cours",
            )
        }
    }
}

@Composable
private fun JobCard(
    job: JobUi,
    onCancel: () -> Unit,
    onPlay: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val visuals = jobVisuals(job)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(visuals.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = visuals.icon,
                        contentDescription = null,
                        tint = visuals.tint,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${if (job.kind == JobKind.LINK) "Lien direct" else "Fichier local"} · ${job.bitrateKbps} kb/s",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.Normal,
                    )
                    Spacer(Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(visuals.tint),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = visuals.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = visuals.tint,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (job.status == JobStatus.RUNNING) {
                Spacer(Modifier.height(14.dp))
                if (job.progress != null) {
                    LinearProgressIndicator(
                        progress = { job.progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = colors.primary,
                        trackColor = colors.surfaceVariant,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = colors.primary,
                        trackColor = colors.surfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = runningDetail(job),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    job.progress?.let { percent ->
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$percent %",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (job.status == JobStatus.FAILED) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                ) {
                    Text(
                        text = job.error ?: "La conversion a échoué sans message détaillé.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 18.sp,
                    )
                }
            }

            if (job.status == JobStatus.DONE) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onPlay,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lire", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(4.dp))
                    TextButton(
                        onClick = onShare,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Partager", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Enregistré dans Musique/MP3 Studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    fontWeight = FontWeight.Normal,
                )
            }

            if (job.isActive) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Annuler", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun runningDetail(job: JobUi): String = when (job.phase) {
    JobContract.PHASE_DOWNLOADING -> if (job.bytes > 0L) {
        "${formatBytes(job.bytes)} reçus"
    } else {
        "Connexion au serveur…"
    }

    JobContract.PHASE_CONVERTING -> "Extraction audio et encodage libmp3lame"
    JobContract.PHASE_SAVING -> "Publication dans la bibliothèque Musique"
    else -> "Traitement en cours…"
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.FRENCH, "%.1f Mo", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.FRENCH, "%.0f Ko", bytes / 1024.0)
    else -> "$bytes o"
}

@Composable
private fun EmptyActivityCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Aucune conversion pour l'instant",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Vos MP3 apparaîtront ici et dans Musique/MP3 Studio.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PrivacyFooter() {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(
            modifier = Modifier.fillMaxWidth(0.35f),
            color = colors.outlineVariant,
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = colors.outline,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Vos fichiers restent sur cet appareil. Aucun compte, aucune télémétrie.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
        }
    }
}

