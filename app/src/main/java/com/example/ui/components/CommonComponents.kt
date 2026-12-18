package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.TempleBuddhist
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ArticleContentType
import com.example.data.model.ContentArticle

@Composable
fun StudyCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickableModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Card(
        modifier = clickableModifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun CategoryBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ArticleCard(
    article: ContentArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visual = subjectVisualFor(article.subjectId.ifBlank { article.categoryLabel })
    StudyCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("article_card_${article.id}"),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (article.featuredImage.isNotBlank()) {
                AsyncImage(
                    model = article.featuredImage,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(visual.pastelContainer)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(visual.pastelContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = article.categoryLabel,
                        tint = visual.tintColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(
                        text = article.categoryLabel,
                        containerColor = visual.pastelContainer,
                        contentColor = visual.tintColor
                    )
                    if (article.examYear.isNotBlank()) {
                        CategoryBadge(
                            text = article.examYear,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open article",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        if (article.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = article.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (article.contentType == ArticleContentType.CURRENT_AFFAIRS && article.publishedDate.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = article.publishedDate,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    StudyCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(12.dp))
                action()
            }
        }
    }
}

data class SubjectVisual(
    val icon: ImageVector,
    val pastelContainer: Color,
    val tintColor: Color
)

@Composable
fun subjectVisualFor(keyOrLabel: String): SubjectVisual {
    val isDark = MaterialTheme.colorScheme.background == Color(0xFF121212) || isSystemInDarkTheme()
    val k = keyOrLabel.lowercase()
    return when {
        k.contains("universe") || k.contains("ब्रह्माण्ड") -> SubjectVisual(
            icon = Icons.Default.RocketLaunch,
            pastelContainer = if (isDark) Color(0xFF1E294D) else Color(0xFFE8EAF6),
            tintColor = if (isDark) Color(0xFF9FA8DA) else Color(0xFF283593)
        )
        k.contains("worldgeography") || k.contains("विश्वको भूगोल") -> SubjectVisual(
            icon = Icons.Default.Public,
            pastelContainer = if (isDark) Color(0xFF1A3352) else Color(0xFFE3F2FD),
            tintColor = if (isDark) Color(0xFF64B5F6) else Color(0xFF1565C0)
        )
        k.contains("nplgeography") || k.contains("भूगोल") -> SubjectVisual(
            icon = Icons.Default.Terrain,
            pastelContainer = if (isDark) Color(0xFF18382B) else Color(0xFFE8F5E9),
            tintColor = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
        )
        k.contains("worldhistory") || k.contains("nplhistory") || k.contains("इतिहास") -> SubjectVisual(
            icon = Icons.Default.HistoryEdu,
            pastelContainer = if (isDark) Color(0xFF3E2D14) else Color(0xFFFFF8E1),
            tintColor = if (isDark) Color(0xFFFFCA28) else Color(0xFFEF6C00)
        )
        k.contains("culture") || k.contains("धार्मिक") || k.contains("सांस्कृतिक") -> SubjectVisual(
            icon = Icons.Default.TempleBuddhist,
            pastelContainer = if (isDark) Color(0xFF3A203E) else Color(0xFFF3E5F5),
            tintColor = if (isDark) Color(0xFFCE93D8) else Color(0xFF7B1FA2)
        )
        k.contains("economy") || k.contains("आर्थिक") -> SubjectVisual(
            icon = Icons.Default.AttachMoney,
            pastelContainer = if (isDark) Color(0xFF17362F) else Color(0xFFE0F2F1),
            tintColor = if (isDark) Color(0xFF4DB6AC) else Color(0xFF00695C)
        )
        k.contains("science") || k.contains("विज्ञान") -> SubjectVisual(
            icon = Icons.Default.Science,
            pastelContainer = if (isDark) Color(0xFF1C353C) else Color(0xFFE0F7FA),
            tintColor = if (isDark) Color(0xFF4DD0E1) else Color(0xFF00838F)
        )
        k.contains("sports") || k.contains("खेलकुद") -> SubjectVisual(
            icon = Icons.Default.SportsSoccer,
            pastelContainer = if (isDark) Color(0xFF3D2218) else Color(0xFFFBE9E7),
            tintColor = if (isDark) Color(0xFFFFAB91) else Color(0xFFD84315)
        )
        k.contains("international") || k.contains("अन्तराष्ट्रिय") -> SubjectVisual(
            icon = Icons.Default.AccountBalance,
            pastelContainer = if (isDark) Color(0xFF22304A) else Color(0xFFE3F2FD),
            tintColor = if (isDark) Color(0xFF90CAF9) else Color(0xFF0277BD)
        )
        k.contains("iq") || k.contains("बौद्धिक") -> SubjectVisual(
            icon = Icons.Default.Psychology,
            pastelContainer = if (isDark) Color(0xFF2B2447) else Color(0xFFEDE7F6),
            tintColor = if (isDark) Color(0xFFB39DDB) else Color(0xFF512DA8)
        )
        k.contains("gorkhapatra") || k.contains("गोरखापत्र") -> SubjectVisual(
            icon = Icons.Default.Newspaper,
            pastelContainer = if (isDark) Color(0xFF3A203E) else Color(0xFFF3E5F5),
            tintColor = if (isDark) Color(0xFFCE93D8) else Color(0xFF7B1FA2)
        )
        k.contains("old_question") || k.contains("प्रश्नपत्र") -> SubjectVisual(
            icon = Icons.Default.Description,
            pastelContainer = if (isDark) Color(0xFF3D1E26) else Color(0xFFFFEBEE),
            tintColor = if (isDark) Color(0xFFEF9A9A) else Color(0xFFC62828)
        )
        k.contains("subjective") || k.contains("विषयगत") -> SubjectVisual(
            icon = Icons.Default.EditNote,
            pastelContainer = if (isDark) Color(0xFF1C353C) else Color(0xFFE0F7FA),
            tintColor = if (isDark) Color(0xFF4DD0E1) else Color(0xFF00838F)
        )
        k.contains("current_affairs") -> SubjectVisual(
            icon = Icons.Default.AutoAwesome,
            pastelContainer = if (isDark) Color(0xFF1A3352) else Color(0xFFE3F2FD),
            tintColor = if (isDark) Color(0xFF64B5F6) else Color(0xFF1565C0)
        )
        else -> SubjectVisual(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            pastelContainer = if (isDark) Color(0xFF1A3352) else Color(0xFFE3F2FD),
            tintColor = if (isDark) Color(0xFF64B5F6) else Color(0xFF1565C0)
        )
    }
}

@Composable
fun SplashOverlay() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.82f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        label = "splash_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0D47A1), Color(0xFF1565C0), Color(0xFF1E88E5))
                )
            )
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale)
                .alpha(alpha)
                .padding(32.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 12.dp,
                color = Color(0xFF1461AF),
                modifier = Modifier.size(112.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_app_icon),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFFFD54F)
            )
        }
    }
}
