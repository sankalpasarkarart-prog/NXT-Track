package com.purpleglass.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.purpleglass.music.R
import com.purpleglass.music.data.ai.CuratedArtistOption
import com.purpleglass.music.data.ai.IndianMusicCatalog
import com.purpleglass.music.ui.theme.ExpressiveSurface
import com.purpleglass.music.ui.theme.LocalEvergreenColors
import com.purpleglass.music.ui.theme.SatoshiFontFamily
import com.purpleglass.music.ui.theme.SfProFontFamily
import com.purpleglass.music.ui.theme.expressiveTouchReactive
import com.purpleglass.music.util.Haptics

/**
 * 3-Step Spotify-style Onboarding Flow:
 * 1) User's Name
 * 2) Preferred Music Languages (English + all major languages across India)
 * 3) Dynamic Popular Artists tailored strictly to selected languages
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    artistAvatars: Map<String, String> = emptyMap(),
    onLoadArtistAvatars: (List<String>) -> Unit = {},
    onCompleteOnboarding: (name: String, languages: List<String>, artists: List<String>) -> Unit
) {
    val palette = LocalEvergreenColors.current
    val context = LocalContext.current
    val view = LocalView.current

    var step by remember { mutableIntStateOf(0) } // 0 = Name, 1 = Languages, 2 = Artists
    var name by remember { mutableStateOf("") }
    val selectedLanguages = remember { mutableStateListOf<String>() }
    val selectedArtists = remember { mutableStateListOf<String>() }

    val dynamicArtists = remember(selectedLanguages.toList()) {
        IndianMusicCatalog.artistsForLanguages(selectedLanguages.toList())
    }

    LaunchedEffect(step, dynamicArtists) {
        if (step == 2 && dynamicArtists.isNotEmpty()) {
            onLoadArtistAvatars(dynamicArtists.map { it.name })
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState >= initialState
                (slideInHorizontally(tween(340, easing = EaseOutCubic)) { if (forward) it else -it } +
                    fadeIn(tween(280))) togetherWith
                    (slideOutHorizontally(tween(280, easing = EaseInOutCubic)) { if (forward) -it else it } +
                        fadeOut(tween(220)))
            },
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            label = "onboardingStep"
        ) { activeStep ->
            when (activeStep) {
                0 -> {
                    val scroll = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scroll),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ExpressiveSurface(
                            shape = RoundedCornerShape(32.dp),
                            containerColor = palette.surfaceLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.nxt_track_logo),
                                    contentDescription = "NXT Track Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontFamily = SfProFontFamily, fontWeight = FontWeight.Medium)) {
                                            append("Welcome to ")
                                        }
                                        withStyle(SpanStyle(fontFamily = SatoshiFontFamily, fontWeight = FontWeight.Bold)) {
                                            append("NXT ")
                                        }
                                        withStyle(
                                            SpanStyle(
                                                fontFamily = SfProFontFamily,
                                                fontWeight = FontWeight.Normal,
                                                fontStyle = FontStyle.Italic
                                            )
                                        ) {
                                            append("Track")
                                        }
                                    },
                                    color = palette.textPrimary,
                                    fontSize = 25.sp,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "100% private ad-free music, lyrics, and an on-device taste engine that learns what you love.",
                                    color = palette.textSecondary,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 13.5.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 19.sp
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text("Your Name", fontFamily = SfProFontFamily) },
                                    placeholder = { Text("Enter your name", fontFamily = SfProFontFamily) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = {
                                            if (name.isNotBlank()) {
                                                Haptics.tick(context, view, strong = true)
                                                step = 1
                                            }
                                        }
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = palette.primary,
                                        unfocusedBorderColor = palette.outline,
                                        focusedLabelColor = palette.primary,
                                        unfocusedLabelColor = palette.textSecondary,
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary,
                                        cursorColor = palette.primary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                Button(
                                    onClick = {
                                        if (name.isNotBlank()) {
                                            Haptics.tick(context, view, strong = true)
                                            step = 1
                                        }
                                    },
                                    enabled = name.isNotBlank(),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.evergreenBrand,
                                        contentColor = palette.onPrimaryContainer,
                                        disabledContainerColor = palette.surfaceHigh
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                ) {
                                    Text(
                                        text = "Continue",
                                        fontFamily = SatoshiFontFamily,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { step = 0 }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = palette.textPrimary
                                )
                            }
                            Column {
                                Text(
                                    text = "Step 2 of 3",
                                    color = palette.primary,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Pick your music languages",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                )
                            }
                        }
                        Text(
                            text = "Select one or more languages to personalize your artists and feed, ${name.trim()}.",
                            color = palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            fontSize = 13.5.sp,
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 14.dp)
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IndianMusicCatalog.LANGUAGES.forEach { lang ->
                                    val selected = lang.id in selectedLanguages
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) palette.primaryContainer else palette.surfaceLow,
                                        label = "langBg_${lang.id}"
                                    )
                                    val borderCol by animateColorAsState(
                                        targetValue = if (selected) palette.primary else palette.outline,
                                        label = "langBorder_${lang.id}"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(bg)
                                            .border(if (selected) 1.4.dp else 0.8.dp, borderCol, RoundedCornerShape(20.dp))
                                            .expressiveTouchReactive {
                                                Haptics.tick(context, view, strong = false)
                                                if (selected) selectedLanguages.remove(lang.id) else selectedLanguages.add(lang.id)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = lang.name,
                                                color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
                                                fontFamily = SatoshiFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                            Text(
                                                text = lang.nativeLabel,
                                                color = if (selected) palette.onPrimaryContainer.copy(alpha = 0.78f) else palette.textSecondary,
                                                fontFamily = SfProFontFamily,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                        if (selected) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                Haptics.tick(context, view, strong = true)
                                // Drop stale artists if user unselected a language
                                val validArtistNames = IndianMusicCatalog.artistsForLanguages(selectedLanguages.toList())
                                    .map { it.name }.toSet()
                                selectedArtists.removeAll { it !in validArtistNames }
                                step = 2
                            },
                            enabled = selectedLanguages.isNotEmpty(),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.evergreenBrand,
                                contentColor = palette.onPrimaryContainer,
                                disabledContainerColor = palette.surfaceHigh
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text(
                                text = if (selectedLanguages.isEmpty()) "Choose at least 1 language" else "Next: Choose Artists",
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp
                            )
                        }
                    }
                }

                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { step = 1 }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = palette.textPrimary
                                )
                            }
                            Column {
                                Text(
                                    text = "Step 3 of 3",
                                    color = palette.primary,
                                    fontFamily = SfProFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Choose artists you like",
                                    color = palette.textPrimary,
                                    fontFamily = SatoshiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                )
                            }
                        }
                        Text(
                            text = "Showing artists for ${selectedLanguages.joinToString(", ")}. Pick a few to tune your feed.",
                            color = palette.textSecondary,
                            fontFamily = SfProFontFamily,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 14.dp)
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            val chunked = dynamicArtists.chunked(3)
                            chunked.forEach { rowArtists ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowArtists.forEach { artist ->
                                        val isChosen = artist.name in selectedArtists
                                        ArtistOnboardingCard(
                                            artist = artist,
                                            avatarUrl = artistAvatars[artist.name],
                                            selected = isChosen,
                                            onClick = {
                                                Haptics.tick(context, view, strong = false)
                                                if (isChosen) selectedArtists.remove(artist.name) else selectedArtists.add(artist.name)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowArtists.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                Haptics.tick(context, view, strong = true)
                                onCompleteOnboarding(
                                    name.trim(),
                                    selectedLanguages.toList(),
                                    selectedArtists.toList()
                                )
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.evergreenBrand,
                                contentColor = palette.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text(
                                text = if (selectedArtists.isEmpty()) "Skip & Start Listening" else "Done (${selectedArtists.size} selected)",
                                fontFamily = SatoshiFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistOnboardingCard(
    artist: CuratedArtistOption,
    avatarUrl: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalEvergreenColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) palette.primaryContainer else palette.surfaceLow)
            .border(
                width = if (selected) 1.6.dp else 0.7.dp,
                color = if (selected) palette.primary else palette.outline,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            SubcomposeAsyncImage(
                model = avatarUrl,
                contentDescription = artist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(70.dp)
                    .clip(CircleShape),
                loading = {
                    ArtistMonogramAvatar(name = artist.name, accentHex = artist.accentHex)
                },
                error = {
                    ArtistMonogramAvatar(name = artist.name, accentHex = artist.accentHex)
                }
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(palette.primary)
                        .border(1.5.dp, palette.surfaceLow, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = palette.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = artist.name,
            color = if (selected) palette.onPrimaryContainer else palette.textPrimary,
            fontFamily = SatoshiFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = artist.languageId,
            color = if (selected) palette.onPrimaryContainer.copy(alpha = 0.78f) else palette.textMuted,
            fontFamily = SfProFontFamily,
            fontSize = 10.5.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun ArtistMonogramAvatar(name: String, accentHex: Long) {
    val initials = name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "♪" }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(accentHex)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = Color.White,
            fontFamily = SatoshiFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp
        )
    }
}
