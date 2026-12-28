package app.moneymanager.ui.kit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.moneymanager.R
import app.moneymanager.data.FaceStore
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.over
import androidx.compose.material3.Text as RawText

@DrawableRes
fun faceImage(id: String?): Int? = when (id) {
    "man_crop" -> R.drawable.face_man_crop
    "hijab_rose" -> R.drawable.face_hijab_rose
    "man_beard" -> R.drawable.face_man_beard
    "woman_long" -> R.drawable.face_woman_long
    "grandpa" -> R.drawable.face_grandpa
    "grandma" -> R.drawable.face_grandma
    "man_curls" -> R.drawable.face_man_curls
    "hijab_blue" -> R.drawable.face_hijab_blue
    "woman_bob" -> R.drawable.face_woman_bob
    "man_glasses" -> R.drawable.face_man_glasses
    "woman_curls" -> R.drawable.face_woman_curls
    "man_goatee" -> R.drawable.face_man_goatee
    "boy" -> R.drawable.face_boy
    "girl" -> R.drawable.face_girl
    "beanie" -> R.drawable.face_beanie
    "hijab_green" -> R.drawable.face_hijab_green
    "cap" -> R.drawable.face_cap
    "woman_bun" -> R.drawable.face_woman_bun
    "man_dark" -> R.drawable.face_man_dark
    "woman_wavy" -> R.drawable.face_woman_wavy
    "elder_chech" -> R.drawable.face_elder_chech
    "hijab_sand" -> R.drawable.face_hijab_sand
    "man_bald" -> R.drawable.face_man_bald
    "woman_dark" -> R.drawable.face_woman_dark
    else -> null
}

@Composable
fun PersonFace(name: String, avatar: String?, size: Dp, modifier: Modifier = Modifier) {
    val hue = hueFor(name)
    val image = faceImage(avatar)
    val round = modifier.size(size).clip(CircleShape)
    if (avatar != null && avatar.startsWith(FaceStore.PHOTO)) {
        val context = LocalContext.current
        val photo by produceState(FaceStore.ready(avatar), avatar) { value = FaceStore.load(context, avatar) }
        val bitmap = photo
        if (bitmap != null) Image(bitmap.asImageBitmap(), null, round, contentScale = ContentScale.Crop) else Box(round.background(hue.copy(alpha = 0.28f)))
    } else if (image != null) Box(round.background(Brush.verticalGradient(listOf(Color.White.over(hue, 0.42f), Color.Black.over(hue, 0.08f))))) {
        Image(painterResource(image), null, Modifier.fillMaxSize())
    } else Box(round.background(hue.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
        RawText(initial(name), style = if (size > 80.dp) Type.hero else if (size > 50.dp) Type.figure else Type.bodyStrong)
    }
}

@Composable
fun FaceRing(name: String, avatar: String?, fraction: Float, size: Dp = 48.dp, stroke: Dp = 3.5.dp) {
    Ring(fraction, hueFor(name), size, stroke) { PersonFace(name, avatar, size - stroke * 2 - 3.dp) }
}
