package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse

// Renkli kaplar (primaryContainer, secondaryContainer, tertiaryContainer,
// errorContainer) üstünde yazı ve simge her zaman kabın kendi "on" rengini
// alır. Varsayılan bileşen renkleri (primary, onSurface) yüksek kontrast
// şemalarında bu kapların üstünde 1,5:1 dolayına düşer; seçili ağaç
// satırı, panel başlığındaki sekmeler ve uyarı bantlarındaki düğmeler
// bu yüzden buradaki yardımcılarla renklenir.

/** [kap] zemini üstündeki yazı ve simge rengi; tanınmayan zeminde onSurface. */
fun ColorScheme.kapUstuRengi(kap: Color): Color = contentColorFor(kap).takeOrElse { onSurface }

/** Renkli kap içindeki metin düğmesi: yazı, kabın sağladığı içerik rengini alır. */
@Composable
fun kapUstuMetinDugmesiRenkleri(): ButtonColors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)

/** Renkli kap içindeki çerçeveli düğme: yazı, kabın sağladığı içerik rengini alır. */
@Composable
fun kapUstuCerceveliDugmeRenkleri(): ButtonColors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current)
