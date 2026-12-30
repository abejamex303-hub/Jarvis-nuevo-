package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LibraryBookInfo
import com.example.core.Retrieval
import com.example.ui.components.BookCoverThumbnail
import com.example.ui.components.EditorialCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.SurfaceCardSolid

private val VaultPalettes = listOf(
    Color(0xFF17365D) to Color(0xFF2EE6D6),
    Color(0xFF2C1654) to Color(0xFFFFD147),
    Color(0xFF194534) to Color(0xFF8BE04E),
    Color(0xFF4A1326) to Color(0xFFFF2D55),
)

@Composable
fun LibraryScreen(
    books: List<LibraryBookInfo>,
    libraryBusy: Boolean,
    searchQuery: String,
    searchResults: List<Retrieval.Passage>,
    onImportBooks: () -> Unit,
    onRemoveBook: (String) -> Unit,
    onSearchChange: (String) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Illustrated vault hero card
            item {
                val shape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(SurfaceCardSolid)
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(GlassTopHighlight, GlassBottomFade)),
                            shape,
                        ),
                ) {
                    Image(
                        painter = painterResource(R.drawable.editorial_vault_art_1798606660927),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        ObsidianCanvas.copy(alpha = 0.94f),
                                        ObsidianCanvas.copy(alpha = 0.72f),
                                        ObsidianCanvas.copy(alpha = 0.2f),
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionEyebrow("BÓVEDA DE REFERENCIA", accent = EditorialGold)
                        Text(
                            text = "Tu Biblioteca\nde manuales",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Sube tus PDF, EPUB, Word (.docx), ODT o TXT. JARVIS los indexa en tu teléfono para redactar con tu propio estilo y terminología.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        GradientPrimaryButton(
                            text = if (libraryBusy) "IMPORTANDO..." else "IMPORTAR DOCUMENTOS",
                            icon = Icons.Outlined.UploadFile,
                            enabled = !libraryBusy,
                            onClick = onImportBooks,
                            modifier = Modifier.testTag("import_books_button"),
                        )
                    }
                }
            }

            if (books.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = ResearchCyan) },
                        label = { Text("Probar búsqueda en tus documentos") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input"),
                    )
                }

                if (searchResults.isNotEmpty()) {
                    item {
                        SectionEyebrow(
                            text = "FRAGMENTOS ENCONTRADOS",
                            accent = ResearchCyan,
                            trailing = "${searchResults.size} coincidencias",
                        )
                    }
                    items(searchResults) { passage ->
                        EditorialCard(
                            cornerRadius = 16.dp,
                            borderColor = ResearchCyan.copy(alpha = 0.55f),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusBadge(
                                    text = passage.book,
                                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                    contentColor = ResearchCyan,
                                )
                                Text(
                                    text = passage.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                item {
                    SectionEyebrow(
                        text = "ARCHIVOS INDEXADOS",
                        accent = EditorialGold,
                        trailing = "${books.size} archivo(s)",
                    )
                }
                items(books, key = { it.id }) { book ->
                    val palette = VaultPalettes[(book.title.hashCode() and 0x7FFFFFFF) % VaultPalettes.size]
                    EditorialCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            BookCoverThumbnail(
                                coverColor = palette.first,
                                accentColor = palette.second,
                                badgeText = "${book.chunkCount}f",
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = book.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${book.wordCount} palabras · ${book.chunkCount} fragmentos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onRemoveBook(book.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_remove_book),
                                    tint = OverlordCrimson,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    EditorialCard(cornerRadius = 20.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ResearchCyan.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.4f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = ResearchCyan,
                                    modifier = Modifier
                                        .padding(14.dp)
                                        .size(28.dp),
                                )
                            }
                            Text(
                                text = "Aún no importaste manuales",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Incluso sin archivos, JARVIS investiga en internet y redacta tus manuales de cero.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
