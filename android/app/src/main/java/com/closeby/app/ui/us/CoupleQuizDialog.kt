package com.closeby.app.ui.us

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.closeby.app.data.model.CoupleQuizRound
import com.closeby.app.data.model.CoupleRoomState
import com.closeby.app.data.model.PartnerRole
import com.closeby.app.data.model.QuizCategory
import com.closeby.app.data.model.QuizRoundStatus
import com.closeby.app.data.quiz.CoupleQuizDeck
import com.closeby.app.data.quiz.CoupleQuizQuestion
import com.closeby.app.ui.theme.ClayAvatarBadge
import com.closeby.app.ui.theme.ClayCard
import com.closeby.app.ui.theme.ClayIconButton
import com.closeby.app.ui.theme.ClayPrimaryButton
import com.closeby.app.ui.theme.CloseByTheme
import com.closeby.app.ui.theme.CloseByType
import com.closeby.app.util.DateUtils

private data class QuizGenreItem(
    val category: QuizCategory?,
    val emoji: String,
    val label: String
)

private val QUIZ_GENRE_ITEMS = listOf(
    QuizGenreItem(null, "🎲", "Mix"),
    QuizGenreItem(QuizCategory.THIS_OR_THAT, "⚡", "This or That"),
    QuizGenreItem(QuizCategory.WHOS_MORE_LIKELY, "👀", "More Likely"),
    QuizGenreItem(QuizCategory.DAILY_FUN, "☀️", "Daily & Fun"),
    QuizGenreItem(QuizCategory.DEEP_SWEET, "💛", "Deep & Sweet")
)

@Composable
fun CoupleQuizDialog(
    state: CoupleRoomState,
    onDismiss: () -> Unit,
    onStartRound: (CoupleQuizQuestion, String) -> Unit,
    onSubmitAnswer: (CoupleQuizRound, String) -> Unit,
    onDeleteRound: (String) -> Unit,
    onResetCategory: (QuizCategory?) -> Unit
) {
    val colors = CloseByTheme.colors
    val boyName = if (state.myRole == PartnerRole.BOY) state.me.name else state.partner.name
    val girlName = if (state.myRole == PartnerRole.GIRL) state.me.name else state.partner.name

    val activeRound = state.quizRounds.firstOrNull { it.status == QuizRoundStatus.WAITING_FOR_PARTNER }
    val revealedRounds = state.quizRounds.filter { it.status == QuizRoundStatus.REVEALED }
    val latestRevealed = revealedRounds.firstOrNull()
    val answeredIds = state.answeredQuizIds

    // Ask composer state (built-in 400-question deck only — NO custom questions)
    var selectedCategory by remember { mutableStateOf<QuizCategory?>(null) } // null = Mix (all 400)
    var currentQuestion by remember {
        mutableStateOf(
            CoupleQuizDeck.nextShuffledQuestion(category = null, answeredQuestionIds = answeredIds)
        )
    }

    // Keep previewed question strictly unanswered & synced with selectedCategory
    LaunchedEffect(selectedCategory, answeredIds) {
        val current = currentQuestion
        val needsNew = current == null ||
            (selectedCategory != null && current.category != selectedCategory) ||
            current.id in answeredIds
        if (needsNew) {
            currentQuestion = CoupleQuizDeck.nextShuffledQuestion(
                category = selectedCategory,
                answeredQuestionIds = answeredIds,
                excludeId = current?.id
            )
        }
    }

    var selectedOption by remember(currentQuestion?.id) { mutableStateOf("") }
    var noteAnswer by remember(currentQuestion?.id) { mutableStateOf("") }
    var showAskComposer by remember(activeRound?.id) { mutableStateOf(false) }

    // Answering state
    var myReplyOption by remember(activeRound?.id) { mutableStateOf("") }
    var myReplyNote by remember(activeRound?.id) { mutableStateOf("") }

    // History expand & delete confirm state
    var expandedHistoryId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    val isMyTurnToAnswer = activeRound != null && activeRound.starterRole != state.myRole
    val isWaitingForPartner = activeRound != null && activeRound.starterRole == state.myRole
    val showingAskMode = activeRound == null && (showAskComposer || latestRevealed == null)

    val poolRemaining = CoupleQuizDeck.remainingCount(selectedCategory, answeredIds)
    val poolTotal = CoupleQuizDeck.totalCount(selectedCategory)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ClayCard(
            stitched = true,
            showLip = true,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pinned Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Couple Quiz",
                            color = colors.text,
                            style = CloseByType.title
                        )
                        Text(
                            text = when {
                                isMyTurnToAnswer -> "${activeRound?.starterName?.ifBlank { state.partner.name }} is waiting for you!"
                                isWaitingForPartner -> "Waiting for ${state.partner.name} to reveal"
                                showingAskMode -> "$poolRemaining/$poolTotal unanswered in ${selectedCategory?.label ?: "Mix"}"
                                else -> "Latest reveal • ${revealedRounds.size} saved"
                            },
                            color = colors.subtext,
                            style = CloseByType.caption.copy(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ClayIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss
                    )
                }

                // Scrollable Middle Zone
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        isMyTurnToAnswer -> {
                            val round = activeRound ?: return@Column
                            val cat = QuizCategory.fromName(round.category)
                            QuizQuestionHeroCard(
                                category = cat,
                                questionText = round.questionText
                            )

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.butter,
                                border = BorderStroke(1.2.dp, colors.butterDeep),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ClayAvatarBadge(role = round.starterRole, size = 28.dp)
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFF4A3928),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${round.starterName.ifBlank { state.partner.name }}'s answer is locked until you pick",
                                        color = Color(0xFF4A3928),
                                        style = CloseByType.captionBold
                                    )
                                }
                            }

                            QuizOptionPicker(
                                category = cat,
                                options = round.options,
                                boyName = boyName,
                                girlName = girlName,
                                selectedOption = myReplyOption,
                                onSelectOption = {
                                    myReplyOption = it
                                    if (cat != QuizCategory.DAILY_FUN && cat != QuizCategory.DEEP_SWEET) {
                                        myReplyNote = ""
                                    }
                                }
                            )

                            if (cat == QuizCategory.DAILY_FUN || cat == QuizCategory.DEEP_SWEET) {
                                OutlinedTextField(
                                    value = myReplyNote,
                                    onValueChange = { if (it.length <= 200) myReplyNote = it },
                                    label = { Text("Or type your own answer") },
                                    singleLine = false,
                                    maxLines = 3,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = colors.text,
                                        unfocusedTextColor = colors.text,
                                        focusedBorderColor = colors.coral,
                                        unfocusedBorderColor = colors.border
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        isWaitingForPartner -> {
                            val round = activeRound ?: return@Column
                            val cat = QuizCategory.fromName(round.category)
                            QuizQuestionHeroCard(
                                category = cat,
                                questionText = round.questionText
                            )

                            QuizRevealRow(
                                boyName = boyName,
                                girlName = girlName,
                                boyText = if (state.myRole == PartnerRole.BOY) round.displayAnswer(PartnerRole.BOY, boyName, girlName) else null,
                                girlText = if (state.myRole == PartnerRole.GIRL) round.displayAnswer(PartnerRole.GIRL, boyName, girlName) else null,
                                isMatch = false,
                                myRole = state.myRole
                            )

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surfaceAlt,
                                border = BorderStroke(1.2.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Waiting for ${state.partner.name} to answer & reveal",
                                        color = colors.subtext,
                                        style = CloseByType.captionBold,
                                        textAlign = TextAlign.Center
                                    )
                                    if (confirmDeleteId == round.id) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ClayPrimaryButton(
                                                text = "Keep",
                                                onClick = { confirmDeleteId = null },
                                                containerColor = colors.surface,
                                                borderColor = colors.border,
                                                contentColor = colors.text,
                                                modifier = Modifier.weight(1f)
                                            )
                                            ClayPrimaryButton(
                                                text = "End Round",
                                                onClick = {
                                                    onDeleteRound(round.id)
                                                    confirmDeleteId = null
                                                },
                                                containerColor = Color(0xFFA44B37),
                                                borderColor = Color(0xFF7D3424),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else {
                                        val deleteInk = if (colors.isNight) colors.coral else Color(0xFFA44B37)
                                        Surface(
                                            onClick = { confirmDeleteId = round.id },
                                            shape = RoundedCornerShape(12.dp),
                                            color = colors.surface,
                                            border = BorderStroke(1.2.dp, deleteInk),
                                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Cancel round",
                                                    tint = deleteInk,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Cancel round",
                                                    color = deleteInk,
                                                    style = CloseByType.captionBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        showingAskMode -> {
                            // Sleek Single-Row Horizontal Genre Rail (thumb-friendly, zero wrapping clutter)
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(QUIZ_GENRE_ITEMS) { item ->
                                    val selected = selectedCategory == item.category
                                    val leftCount = CoupleQuizDeck.remainingCount(item.category, answeredIds)
                                    GenrePill(
                                        emoji = item.emoji,
                                        label = item.label,
                                        remaining = leftCount,
                                        selected = selected,
                                        onClick = {
                                            selectedCategory = item.category
                                            currentQuestion = CoupleQuizDeck.nextShuffledQuestion(
                                                category = item.category,
                                                answeredQuestionIds = answeredIds,
                                                excludeId = currentQuestion?.id
                                            )
                                        }
                                    )
                                }
                            }

                            val q = currentQuestion
                            if (q == null) {
                                // All prompts in this genre (or Mix) have been answered — warm completion card!
                                ClayCard(
                                    cornerRadius = 20.dp,
                                    containerColor = colors.butter,
                                    borderColor = colors.butterDeep,
                                    lipColor = colors.butterDeep,
                                    showLip = true,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text("🎉", fontSize = 30.sp)
                                        Text(
                                            text = "All $poolTotal answered!",
                                            color = Color(0xFF4A3928),
                                            style = CloseByType.title.copy(fontFeatureSettings = "tnum"),
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "You've completed every prompt in ${selectedCategory?.label ?: "Mix"}. Pick another genre or reset to play again.",
                                            color = Color(0xFF6B5335),
                                            style = CloseByType.caption,
                                            textAlign = TextAlign.Center
                                        )
                                        ClayPrimaryButton(
                                            text = if (selectedCategory != null) {
                                                "Reset ${selectedCategory?.label}"
                                            } else {
                                                "Reset All $poolTotal"
                                            },
                                            leadingIcon = Icons.Rounded.Refresh,
                                            onClick = { onResetCategory(selectedCategory) },
                                            containerColor = Color(0xFF46372E),
                                            borderColor = Color(0xFF332720),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            } else {
                                QuizQuestionHeroCard(
                                    category = q.category,
                                    questionText = q.text,
                                    progressBadge = "$poolRemaining/$poolTotal left",
                                    canShuffle = poolRemaining > 1,
                                    onShuffle = {
                                        currentQuestion = CoupleQuizDeck.nextShuffledQuestion(
                                            category = selectedCategory,
                                            answeredQuestionIds = answeredIds,
                                            excludeId = q.id
                                        )
                                    }
                                )

                                QuizOptionPicker(
                                    category = q.category,
                                    options = q.options,
                                    boyName = boyName,
                                    girlName = girlName,
                                    selectedOption = selectedOption,
                                    onSelectOption = {
                                        selectedOption = it
                                        if (q.category != QuizCategory.DAILY_FUN &&
                                            q.category != QuizCategory.DEEP_SWEET
                                        ) {
                                            noteAnswer = ""
                                        }
                                    }
                                )

                                if (q.category == QuizCategory.DAILY_FUN ||
                                    q.category == QuizCategory.DEEP_SWEET
                                ) {
                                    OutlinedTextField(
                                        value = noteAnswer,
                                        onValueChange = { if (it.length <= 200) noteAnswer = it },
                                        label = { Text("Or type your own answer") },
                                        singleLine = false,
                                        maxLines = 3,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = colors.text,
                                            unfocusedTextColor = colors.text,
                                            focusedBorderColor = colors.coral,
                                            unfocusedBorderColor = colors.border
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        latestRevealed != null -> {
                            val cat = QuizCategory.fromName(latestRevealed.category)
                            QuizQuestionHeroCard(
                                category = cat,
                                questionText = latestRevealed.questionText,
                                isMatch = latestRevealed.isMatch
                            )
                            QuizRevealRow(
                                boyName = boyName,
                                girlName = girlName,
                                boyText = latestRevealed.displayAnswer(PartnerRole.BOY, boyName, girlName),
                                girlText = latestRevealed.displayAnswer(PartnerRole.GIRL, boyName, girlName),
                                isMatch = latestRevealed.isMatch,
                                myRole = state.myRole
                            )
                        }
                    }

                    // History (Last 20 revealed rounds)
                    if (revealedRounds.isNotEmpty()) {
                        val historyList = if (!showingAskMode && activeRound == null) {
                            revealedRounds.drop(1)
                        } else {
                            revealedRounds
                        }
                        if (historyList.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(colors.border)
                            )
                            Text(
                                text = "PAST ROUNDS (last 20)",
                                color = colors.subtext,
                                style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum")
                            )
                            historyList.take(20).forEach { round ->
                                val cat = QuizCategory.fromName(round.category)
                                val expanded = expandedHistoryId == round.id
                                Surface(
                                    onClick = {
                                        expandedHistoryId = if (expanded) null else round.id
                                        if (expanded && confirmDeleteId == round.id) confirmDeleteId = null
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.surfaceAlt,
                                    border = BorderStroke(
                                        1.dp,
                                        if (expanded) colors.coral else colors.border
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = round.questionText,
                                                    color = colors.text,
                                                    style = CloseByType.bodyBold,
                                                    maxLines = if (expanded) 3 else 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${cat.emoji} ${cat.label} • ${DateUtils.formatRelativeTime(round.updatedAtMillis)}",
                                                    color = colors.subtext,
                                                    style = CloseByType.caption,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (round.isMatch) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = colors.butter
                                                ) {
                                                    Text(
                                                        text = "✨ Match",
                                                        color = Color(0xFF4A3928),
                                                        style = CloseByType.captionBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (expanded) {
                                            QuizRevealRow(
                                                boyName = boyName,
                                                girlName = girlName,
                                                boyText = round.displayAnswer(PartnerRole.BOY, boyName, girlName),
                                                girlText = round.displayAnswer(PartnerRole.GIRL, boyName, girlName),
                                                isMatch = round.isMatch,
                                                myRole = state.myRole
                                            )
                                            if (confirmDeleteId == round.id) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    ClayPrimaryButton(
                                                        text = "Keep",
                                                        onClick = { confirmDeleteId = null },
                                                        containerColor = colors.surface,
                                                        borderColor = colors.border,
                                                        contentColor = colors.text,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    ClayPrimaryButton(
                                                        text = "Delete",
                                                        onClick = {
                                                            onDeleteRound(round.id)
                                                            confirmDeleteId = null
                                                            expandedHistoryId = null
                                                        },
                                                        containerColor = Color(0xFFA44B37),
                                                        borderColor = Color(0xFF7D3424),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            } else {
                                                val deleteInk = if (colors.isNight) colors.coral else Color(0xFFA44B37)
                                                Surface(
                                                    onClick = { confirmDeleteId = round.id },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = colors.surface,
                                                    border = BorderStroke(1.2.dp, deleteInk),
                                                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = "Delete quiz round",
                                                            tint = deleteInk,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = "Delete round",
                                                            color = deleteInk,
                                                            style = CloseByType.captionBold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Pinned Thumb-Zone Bottom CTA
                when {
                    isMyTurnToAnswer -> {
                        val round = activeRound ?: return@Column
                        val resolved = myReplyNote.trim().ifBlank { myReplyOption }
                        ClayPrimaryButton(
                            text = "Lock & Reveal Answers",
                            enabled = resolved.isNotBlank(),
                            onClick = {
                                onSubmitAnswer(round, resolved)
                                myReplyOption = ""
                                myReplyNote = ""
                                showAskComposer = false
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }

                    showingAskMode -> {
                        val q = currentQuestion
                        val resolved = noteAnswer.trim().ifBlank { selectedOption }
                        if (q != null) {
                            ClayPrimaryButton(
                                text = "Send Question",
                                enabled = resolved.isNotBlank(),
                                onClick = {
                                    onStartRound(q, resolved)
                                    selectedOption = ""
                                    noteAnswer = ""
                                    showAskComposer = false
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            )
                        }
                    }

                    activeRound == null && latestRevealed != null -> {
                        ClayPrimaryButton(
                            text = "Ask Next Question",
                            onClick = {
                                currentQuestion = CoupleQuizDeck.nextShuffledQuestion(
                                    category = selectedCategory,
                                    answeredQuestionIds = answeredIds,
                                    excludeId = latestRevealed.questionId
                                )
                                showAskComposer = true
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenrePill(
    emoji: String,
    label: String,
    remaining: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = CloseByTheme.colors
    val fg = if (selected) Color(0xFFFFFBF5) else colors.text
    val countFg = if (selected) Color(0xFFFFFBF5) else colors.subtext
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colors.coralDeep else colors.surfaceAlt,
        border = BorderStroke(1.2.dp, if (selected) colors.coralDeep else colors.border),
        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "$emoji $label",
                color = fg,
                style = CloseByType.captionBold,
                maxLines = 1,
                softWrap = false
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) Color(0x2E3A291D) else colors.surface
            ) {
                Text(
                    text = remaining.toString(),
                    color = countFg,
                    style = CloseByType.captionBold.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun QuizQuestionHeroCard(
    category: QuizCategory,
    questionText: String,
    progressBadge: String? = null,
    isMatch: Boolean = false,
    canShuffle: Boolean = true,
    onShuffle: (() -> Unit)? = null
) {
    val colors = CloseByTheme.colors
    ClayCard(
        cornerRadius = 20.dp,
        containerColor = colors.surfaceAlt,
        borderColor = if (isMatch) colors.butterDeep else colors.border,
        showLip = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "${category.emoji} ${category.label}",
                        color = colors.text,
                        style = CloseByType.captionBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                when {
                    isMatch -> {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.butter,
                            border = BorderStroke(1.dp, colors.butterDeep)
                        ) {
                            Text(
                                text = "✨ Match!",
                                color = Color(0xFF4A3928),
                                style = CloseByType.captionBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    onShuffle != null && canShuffle -> {
                        Surface(
                            onClick = onShuffle,
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surface,
                            border = BorderStroke(1.2.dp, colors.coralDeep),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle question",
                                    tint = colors.coralDeep,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Shuffle",
                                    color = colors.coralDeep,
                                    style = CloseByType.captionBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = questionText,
                color = colors.text,
                style = CloseByType.title.copy(lineHeight = 24.sp)
            )
            if (progressBadge != null) {
                Text(
                    text = progressBadge,
                    color = colors.subtext,
                    style = CloseByType.caption.copy(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun QuizOptionPicker(
    category: QuizCategory,
    options: List<String>,
    boyName: String,
    girlName: String,
    selectedOption: String,
    onSelectOption: (String) -> Unit
) {
    val colors = CloseByTheme.colors
    if (category == QuizCategory.WHOS_MORE_LIKELY) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(PartnerRole.BOY to boyName, PartnerRole.GIRL to girlName).forEach { (role, name) ->
                val active = selectedOption.equals(role.name, ignoreCase = true)
                Surface(
                    onClick = { onSelectOption(role.name) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (active) colors.coralDeep else colors.surfaceAlt,
                    border = BorderStroke(
                        width = if (active) 2.dp else 1.2.dp,
                        color = if (active) colors.coralDeep else colors.border
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 84.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClayAvatarBadge(role = role, size = 38.dp)
                        Text(
                            text = name.ifBlank { if (role == PartnerRole.BOY) "Boy" else "Girl" },
                            color = if (active) Color(0xFFFFFBF5) else colors.text,
                            style = CloseByType.bodyBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { opt ->
                        val active = selectedOption == opt
                        Surface(
                            onClick = { onSelectOption(opt) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) colors.coralDeep else colors.surfaceAlt,
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.2.dp,
                                color = if (active) colors.coralDeep else colors.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = opt,
                                    color = if (active) Color(0xFFFFFBF5) else colors.text,
                                    style = CloseByType.bodyBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizRevealRow(
    boyName: String,
    girlName: String,
    boyText: String?,
    girlText: String?,
    isMatch: Boolean,
    myRole: PartnerRole
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        QuizRevealSideCard(
            role = PartnerRole.BOY,
            name = boyName,
            answer = boyText,
            isMatch = isMatch,
            isSelf = myRole == PartnerRole.BOY,
            modifier = Modifier.weight(1f)
        )
        QuizRevealSideCard(
            role = PartnerRole.GIRL,
            name = girlName,
            answer = girlText,
            isMatch = isMatch,
            isSelf = myRole == PartnerRole.GIRL,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuizRevealSideCard(
    role: PartnerRole,
    name: String,
    answer: String?,
    isMatch: Boolean,
    isSelf: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = CloseByTheme.colors
    val cardBg = if (isMatch) colors.butter else colors.surface
    val cardBorder = if (isMatch) colors.butterDeep else colors.border
    val textColor = if (isMatch) Color(0xFF4A3928) else colors.text
    val subColor = if (isMatch) Color(0xFF6B5335) else colors.subtext

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(BorderStroke(1.5.dp, cardBorder), RoundedCornerShape(18.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ClayAvatarBadge(role = role, size = 38.dp)
        Text(
            text = if (isSelf) "$name (You)" else name,
            color = subColor,
            style = CloseByType.captionBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (answer != null) {
            Text(
                text = answer,
                color = textColor,
                style = CloseByType.bodyBold,
                textAlign = TextAlign.Center
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked",
                    tint = subColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Pending",
                    color = subColor,
                    style = CloseByType.caption
                )
            }
        }
    }
}
