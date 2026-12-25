package com.neel.UpQueer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neel.UpQueer.ui.theme.LocalIsMonochromeTheme

@Composable
fun CommunityWelcomeDialog(
    onDismiss: () -> Unit
) {
    var selectedLang by remember { mutableStateOf("HI") }
    val isBw = LocalIsMonochromeTheme.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (isBw) Color(0xFF0A0A0A) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (isBw) Color.White else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("community_welcome_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (selectedLang == "HI") "❤️ QueerUp में आपका स्वागत है!" else "❤️ Welcome to QueerUp!",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chipColors = if (isBw) {
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.White,
                            selectedLabelColor = Color.Black,
                            containerColor = Color.Black,
                            labelColor = Color(0xFFB3B3B3)
                        )
                    } else {
                        FilterChipDefaults.filterChipColors()
                    }
                    FilterChip(
                        selected = selectedLang == "HI",
                        onClick = { selectedLang = "HI" },
                        colors = chipColors,
                        label = { Text("हिंदी") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedLang == "EN",
                        onClick = { selectedLang = "EN" },
                        colors = chipColors,
                        label = { Text("English") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (selectedLang == "HI") {
                        Text(
                            text = "QueerUp अभी अपने शुरुआती सफर पर है। इसलिए फिलहाल आपके आसपास प्रोफाइल की संख्या कम दिखाई दे सकती है।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "हमारा उद्देश्य सिर्फ एक ऐप बनाना नहीं, बल्कि विश्वास, सम्मान और आपकी निजता के साथ एक बेहतर कम्युनिटी तैयार करना है।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "हमें इस सफर में आपका साथ चाहिए। कुछ समय हमारे साथ बने रहें। धीरे-धीरे नए सदस्य जुड़ेंगे और QueerUp की कम्युनिटी आगे बढ़ेगी।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "एक खास बात ❤️",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "QueerUp की मुख्य सेवाएँ सभी के लिए मुफ्त हैं। Chat, Profile और उपलब्ध सुविधाओं का आनंद लें। हम विज्ञापनों का इस्तेमाल करते हैं, ताकि आपको बिना अनिवार्य सब्सक्रिप्शन के सेवाएँ मिलती रहें।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "आपका विश्वास हमारे लिए किसी भी विज्ञापन या कमाई से बढ़कर है।",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "शुरुआत में हमारा साथ देने के लिए दिल से धन्यवाद!\n\nप्यार और सम्मान के साथ,\nTeam QueerUp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "QueerUp is currently in its early journey, so you may see fewer profiles around you for now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Our goal is not just to build an app, but to create a better community built on trust, respect, and your privacy.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "We need your support on this journey. Stay with us for a little while — new members will gradually join and the QueerUp community will grow.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "A Special Note ❤️",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "QueerUp's core features are free for everyone. Enjoy Chat, Profiles, and all available features. We use advertisements so that you continue to receive services without any mandatory subscription.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Your trust matters more to us than any ad or revenue.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Thank you from the bottom of our hearts for supporting us from the beginning!\n\nWith love and respect,\nTeam QueerUp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("community_welcome_close_button")
                ) {
                    Text(
                        text = if (selectedLang == "HI") "ठीक है / Close" else "Close",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
