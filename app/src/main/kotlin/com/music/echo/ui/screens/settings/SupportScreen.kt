package iad1tya.echo.music.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import iad1tya.echo.music.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val AccentRose = Color(0xFFFF8EC7)
private val AccentViolet = Color(0xFF9F84FF)

private const val SUPPORT_UPI_ID = "gaan.support.sahnaz@fam"
private const val SUPPORT_PAYEE = "Gaan"
private const val DEFAULT_SUPPORT_RUPEES = 100
private val PRESET_AMOUNTS = listOf(50, 100, 250, 500)

private enum class PaymentMethod {
    QR, UPI
}

private data class SupportBenefit(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val tint: Color,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportScreen(
    onBackClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }

    var paymentMethod by remember { mutableStateOf(PaymentMethod.QR) }
    var selectedPreset by rememberSaveable { mutableStateOf<Int?>(DEFAULT_SUPPORT_RUPEES) }
    var customAmountInput by rememberSaveable { mutableStateOf("") }
    var isCustomSelected by rememberSaveable { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    val effectiveAmount = remember(selectedPreset, customAmountInput, isCustomSelected) {
        if (!isCustomSelected) {
            selectedPreset ?: DEFAULT_SUPPORT_RUPEES
        } else {
            customAmountInput.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 100000)
                ?: DEFAULT_SUPPORT_RUPEES
        }
    }

    val paymentUri = remember(effectiveAmount) {
        Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", SUPPORT_UPI_ID)
            .appendQueryParameter("pn", SUPPORT_PAYEE)
            .appendQueryParameter("tn", "Support Gaan Music")
            .appendQueryParameter("am", effectiveAmount.toString())
            .appendQueryParameter("cu", "INR")
            .build()
            .toString()
    }

    val qrBitmap by produceState<Bitmap?>(initialValue = null, key1 = paymentUri) {
        value = withContext(Dispatchers.Default) {
            generateSupportQr(paymentUri)
        }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val benefits = remember {
        listOf(
            SupportBenefit(
                "Zero Ads, Forever",
                "Keep listening clean without interruptions or paywalls.",
                Icons.Outlined.Block,
                AccentRose,
            ),
            SupportBenefit(
                "Cloud & Spotify Sync",
                "Power backend sync, AI mixes, and live playlist matching.",
                Icons.Outlined.Dns,
                Color(0xFF4CD995),
            ),
            SupportBenefit(
                "Faster Updates",
                "Support ongoing Android improvements and stability fixes.",
                Icons.Outlined.SystemUpdate,
                AccentViolet,
            ),
            SupportBenefit(
                "New Features",
                "Fund upcoming audio tools and visual upgrades.",
                Icons.Outlined.AutoAwesome,
                Color(0xFFFFC879),
            ),
        )
    }

    Scaffold(
        containerColor = colors.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Support Gaan",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onSurface,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surface,
                    scrolledContainerColor = colors.surface,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SupportHero()
            }

            item {
                DonationCard(
                    selectedPreset = selectedPreset,
                    isCustomSelected = isCustomSelected,
                    customAmountInput = customAmountInput,
                    effectiveAmount = effectiveAmount,
                    paymentMethod = paymentMethod,
                    qrBitmap = qrBitmap,
                    copied = copied,
                    onSelectPreset = { amount ->
                        isCustomSelected = false
                        selectedPreset = amount
                    },
                    onSelectCustom = {
                        isCustomSelected = true
                        selectedPreset = null
                    },
                    onCustomAmountChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(6)
                        customAmountInput = digits
                    },
                    onMethodChange = { paymentMethod = it },
                    onCopyUpi = {
                        clipboard.setText(AnnotatedString(SUPPORT_UPI_ID))
                        copied = true
                    },
                    onPay = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(paymentUri))
                        try {
                            context.startActivity(
                                Intent.createChooser(intent, "Support Gaan · ₹$effectiveAmount")
                            )
                        } catch (_: ActivityNotFoundException) {
                            scope.launch {
                                snackbarHostState.showSnackbar("No compatible UPI app found on this device")
                            }
                        }
                    },
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeading(
                        title = "Where your contribution goes",
                        subtitle = "100% goes directly toward hosting, APIs, and development.",
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        benefits.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { benefit ->
                                    BenefitCard(
                                        benefit = benefit,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Text(
                        "Made independently for music lovers.",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Thank you for keeping Gaan alive",
                        color = colors.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportHero() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1A162D),
                        Color(0xFF12101D),
                        Color(0xFF0E1B16),
                    )
                )
            )
            .border(
                1.dp,
                Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(28.dp),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.gaan_transparent_logo),
                contentDescription = "Gaan Logo",
                modifier = Modifier.size(64.dp),
            )

            Surface(
                shape = CircleShape,
                color = Color(0xFF1ED760).copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Color(0xFF1ED760).copy(alpha = 0.35f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Verified,
                        contentDescription = null,
                        tint = Color(0xFF1ED760),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "AD-FREE & INDEPENDENT",
                        color = Color(0xFF9DF0B8),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                        ),
                    )
                }
            }

            Text(
                text = "Keep Gaan running",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                textAlign = TextAlign.Center,
            )

            Text(
                text = "Your support pays for cloud sync, AI recommendations, and keeps the app free for everyone.",
                color = Color.White.copy(alpha = 0.76f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    subtitle: String,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            color = colors.onBackground,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            subtitle,
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun BenefitCard(
    benefit: SupportBenefit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .heightIn(min = 132.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerLow)
            .border(
                1.dp,
                colors.outlineVariant.copy(alpha = 0.45f),
                RoundedCornerShape(20.dp),
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(benefit.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                benefit.icon,
                contentDescription = null,
                tint = benefit.tint,
                modifier = Modifier.size(18.dp),
            )
        }

        Text(
            benefit.title,
            color = colors.onSurface,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall,
        )

        Text(
            benefit.description,
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun DonationCard(
    selectedPreset: Int?,
    isCustomSelected: Boolean,
    customAmountInput: String,
    effectiveAmount: Int,
    paymentMethod: PaymentMethod,
    qrBitmap: Bitmap?,
    copied: Boolean,
    onSelectPreset: (Int) -> Unit,
    onSelectCustom: () -> Unit,
    onCustomAmountChange: (String) -> Unit,
    onMethodChange: (PaymentMethod) -> Unit,
    onCopyUpi: () -> Unit,
    onPay: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        "Choose amount",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Default contribution: ₹100",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                ) {
                    Text(
                        text = "₹$effectiveAmount",
                        color = colors.onPrimaryContainer,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Preset amount chips (₹50, ₹100 default, ₹250, ₹500, Custom)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PRESET_AMOUNTS.forEach { amount ->
                    val selected = !isCustomSelected && selectedPreset == amount
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) colors.primary else colors.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPreset(amount) },
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = "₹$amount",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) colors.onPrimary else colors.onSurface,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCustomSelected) colors.primary else colors.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (isCustomSelected) colors.primary else colors.outlineVariant.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .weight(1.1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onSelectCustom),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isCustomSelected) colors.onPrimary else colors.onSurface,
                        )
                    }
                }
            }

            if (isCustomSelected) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = customAmountInput,
                    onValueChange = onCustomAmountChange,
                    label = { Text("Enter amount in INR") },
                    prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                    placeholder = { Text("100") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceContainerHigh)
                    .padding(4.dp),
            ) {
                PaymentTab(
                    title = "QR Code",
                    selected = paymentMethod == PaymentMethod.QR,
                    modifier = Modifier.weight(1f),
                    onClick = { onMethodChange(PaymentMethod.QR) },
                )

                PaymentTab(
                    title = "UPI App / ID",
                    selected = paymentMethod == PaymentMethod.UPI,
                    modifier = Modifier.weight(1f),
                    onClick = { onMethodChange(PaymentMethod.UPI) },
                )
            }

            Spacer(Modifier.height(18.dp))

            AnimatedContent(
                targetState = paymentMethod,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 6 }) togetherWith
                        (fadeOut() + slideOutVertically { -it / 6 })
                },
                label = "paymentContent",
            ) { method ->
                when (method) {
                    PaymentMethod.QR -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(214.dp)
                                    .shadow(6.dp, RoundedCornerShape(20.dp))
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (qrBitmap != null) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "Gaan UPI ₹$effectiveAmount QR code",
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(R.drawable.fam_qr),
                                        contentDescription = "Gaan UPI payment QR code",
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Text(
                                "Scan to pay ₹$effectiveAmount",
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                            )

                            Text(
                                "Google Pay • PhonePe • Paytm • BHIM",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    PaymentMethod.UPI -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surfaceContainerHigh,
                                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            Icons.Outlined.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Column {
                                            Text(
                                                text = "UPI ID",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onSurfaceVariant,
                                            )
                                            Text(
                                                text = SUPPORT_UPI_ID,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.onSurface,
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = onCopyUpi,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (copied) "Copied" else "Copy")
                                    }
                                }
                            }

                            Text(
                                "Tapping below opens your installed UPI app pre-filled with ₹$effectiveAmount.",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = onPay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Icon(
                    Icons.Outlined.Favorite,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "SUPPORT ₹$effectiveAmount VIA UPI",
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun PaymentTab(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            )
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

private fun generateSupportQr(content: String): Bitmap? {
    return try {
        val hints = hashMapOf<EncodeHintType, Any>(
            EncodeHintType.MARGIN to 2,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        )

        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 640, 640, hints)
        val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)

        val dark = AndroidColor.rgb(20, 18, 34)
        val light = AndroidColor.WHITE

        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                bitmap.setPixel(x, y, if (matrix[x, y]) dark else light)
            }
        }
        bitmap
    } catch (_: Exception) {
        null
    }
}
