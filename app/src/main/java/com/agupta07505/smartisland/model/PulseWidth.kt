/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.model

// Width maths for the pulse pill: how wide it grows and how that width splits around the camera hole.
// Centre camera layout: glyph + title on the left of the hole, value on the right.
object PulseWidth {
    // Part of each screen edge kept clear for the clock / status icons. Side cameras and the edge pill
    // share this one number, centre cameras use the LEFT/RIGHT pair below.
    const val EDGE_RESERVE_DP = 72f

    // Ocelys (1.0.0-refonte.7) : la pilule du pulse grandit d'abord pour
    // afficher son contenu au lieu de le couper (retour Miai : titre de
    // téléchargement tronqué, icône rognée). Les anciennes réserves
    // (60 dp horloge / 44 dp icônes) empêchaient l'élargissement alors
    // que l'écran avait la place ; il ne reste qu'une marge de bord. Le
    // pulse est temporaire : il peut couvrir brièvement horloge/icônes,
    // comme la carte déployée (95 % de l'écran). La bulle secondaire
    // garde son espace réservé (bubbleSpanDp) et n'est jamais recouverte.
    const val EDGE_RESERVE_LEFT_DP = 8f
    const val EDGE_RESERVE_RIGHT_DP = 8f

    // BUG-012 (île téléchargement réduite, coins arrondis perdus) : un
    // nom de fichier long faisait grandir la pilule presque jusqu'aux
    // bords de l'écran pour afficher le texte en entier, au détriment
    // des coins arrondis. La mesure des textes du pulse est donc
    // plafonnée ; au-delà, le texte est tronqué avec une ellipse
    // (voir PeakText) et la pilule garde une forme propre, loin des
    // bords. Vaut pour tous les états réduits à texte long :
    // téléchargement, notifications, média (artiste).
    const val MAX_TITLE_DP = 140f
    const val MAX_MESSAGE_DP = 150f
    const val MAX_ARTIST_DP = 80f

    // Side camera: same grow-first rule toward the bubble side.
    const val SIDE_EDGE_RESERVE_DP = 8f

    data class Reserves(val leftDp: Float, val rightDp: Float)

    // The status bar mirrors in RTL (clock first, icons last), so the reserves swap too
    fun edgeReserves(rtl: Boolean): Reserves =
        if (rtl) Reserves(EDGE_RESERVE_RIGHT_DP, EDGE_RESERVE_LEFT_DP) else Reserves(EDGE_RESERVE_LEFT_DP, EDGE_RESERVE_RIGHT_DP)

    /**
     * Room a centre pill can grow into, measured from its settled centre. The 2 sides usually
     * differ: the reserves aren't equal and the bubble takes room from whichever side it sits on.
     */
    data class MaxWidth(val leftDp: Float, val rightDp: Float) {
        val widthDp: Float get() = leftDp + rightDp

        /** Widest pill that grows evenly both ways, so the tighter side is the limit. */
        val symmetricWidthDp: Float get() = 2f * minOf(leftDp, rightDp)

        companion object {
            fun symmetric(widthDp: Float): MaxWidth = MaxWidth(widthDp / 2f, widthDp / 2f)
        }
    }

    data class Fit(val widthDp: Float, val titleMaxDp: Float, val centreShiftDp: Float = 0f)

    // [shiftDp] is the hole's centre relative to the pill's (see cameraShiftDp). The 2 sides of the
    // hole then get different room, and the pill is sized for whichever side wants more.
    fun fit(
        baseDp: Float,
        cameraGapDp: Float,
        titleDp: Float,
        valueDp: Float,
        maxDp: Float,
        shiftDp: Float = 0f
    ): Fit {
        val fixedLeft = SLOT_START_PADDING_DP + SLOT_GLYPH_SIZE_DP + (if (titleDp > 0f) SLOT_PAIR_GAP_DP else 0f)
        val fixedRight = valueDp + SLOT_END_PADDING_DP
        val wantedHalf = maxOf(fixedLeft + titleDp - shiftDp, fixedRight + shiftDp)
        val width = (cameraGapDp + 2f * wantedHalf).coerceIn(baseDp, maxOf(baseDp, maxDp))
        return Fit(width, (rooms(width, cameraGapDp, shiftDp).leftDp - fixedLeft).coerceAtLeast(0f))
    }

    /**
     * Centre camera, notification: glyph + message left of the hole, title alone on the right (no value).
     * The shell grows symmetrically about the settled centre (BUG-012), so a short title ends up
     * mirrored by the room a long message needs; the centre never shifts.
     * [mediaIconDp] is [MEDIA_ICON_DP] for pictures/stickers, else 0. [maxDp] splits evenly around the
     * settled centre. Here [Fit.titleMaxDp] is the title's room on the right.
     */
    fun fitSplit(
        baseDp: Float,
        cameraGapDp: Float,
        messageDp: Float,
        titleDp: Float,
        maxDp: Float,
        shiftDp: Float = 0f,
        mediaIconDp: Float = 0f
    ): Fit = fitSplit(baseDp, cameraGapDp, messageDp, titleDp, MaxWidth.symmetric(maxDp), shiftDp, mediaIconDp)

    fun fitSplit(
        baseDp: Float,
        cameraGapDp: Float,
        messageDp: Float,
        titleDp: Float,
        max: MaxWidth,
        shiftDp: Float = 0f,
        mediaIconDp: Float = 0f
    ): Fit {
        val half = cameraGapDp / 2f
        val fixedRight = splitRightFixedDp(titleDp > 0f)
        // icon sits before the message so a short label isn't pushed into scrolling by it;
        // an icon-only card still reserves its room
        val lead = mediaIconDp.coerceAtLeast(0f)
        val body = if (messageDp > 0f || lead > 0f) SLOT_PAIR_GAP_DP + lead + messageDp else 0f
        val wantLeft = half + SLOT_START_PADDING_DP + SLOT_GLYPH_SIZE_DP + body + SLOT_PAIR_GAP_DP
        // BUG-012 (asymétrie) : la coquille grandit symétriquement autour
        // du centre de la pilule au repos, jamais décalée d'un côté.
        val halfWidth = symmetricHalfWidth(baseDp, max, shiftDp, wantLeft, half + fixedRight + titleDp)
        return Fit(2f * halfWidth, (halfWidth - shiftDp - half - fixedRight).coerceAtLeast(0f))
    }

    /**
     * Centre camera, events with an external title (network, song, device, caller, file): glyph + title
     * left of the hole, value right. The shell grows symmetrically about the settled centre (BUG-012),
     * like [fitSplit]; the value stays at the end edge, mirrored by the title's room.
     */
    fun fitPerSide(
        baseDp: Float,
        cameraGapDp: Float,
        titleDp: Float,
        valueDp: Float,
        maxDp: Float,
        shiftDp: Float = 0f
    ): Fit = fitPerSide(baseDp, cameraGapDp, titleDp, valueDp, MaxWidth.symmetric(maxDp), shiftDp)

    fun fitPerSide(
        baseDp: Float,
        cameraGapDp: Float,
        titleDp: Float,
        valueDp: Float,
        max: MaxWidth,
        shiftDp: Float = 0f
    ): Fit {
        val half = cameraGapDp / 2f
        val fixedLeft = SLOT_START_PADDING_DP + SLOT_GLYPH_SIZE_DP + (if (titleDp > 0f) SLOT_PAIR_GAP_DP else 0f)
        // BUG-012 (asymétrie) : même symétrie que fitSplit.
        val halfWidth = symmetricHalfWidth(
            baseDp, max, shiftDp, half + fixedLeft + titleDp, half + valueDp + SLOT_END_PADDING_DP
        )
        return Fit(2f * halfWidth, (halfWidth + shiftDp - half - fixedLeft).coerceAtLeast(0f))
    }

    /**
     * BUG-012 (île réduite, asymétrie étrange signalée par Miai le
     * 2026-12-17 sur la 1.1.4 : « C'est étrange (asymétrique) mais ça
     * reste rond et animé ») : avant, chaque côté du pulse caméra
     * centrale prenait sa propre largeur et le centre de la coquille se
     * décalait du côté du texte long. La coquille grandit maintenant
     * symétriquement autour du centre de la pilule au repos (le côté
     * long est reflété de l'autre côté, centreShift toujours 0), bornée
     * par le côté le plus étroit pour ne jamais recouvrir la bulle
     * secondaire ni sortir de l'écran. [wantLeft]/[wantRight] sont
     * mesurés depuis l'axe du trou ; [shiftDp] est le décalage du trou
     * par rapport au centre au repos. Au-delà de la borne, le texte est
     * tronqué avec une ellipse, comme avant.
     */
    private fun symmetricHalfWidth(
        baseDp: Float,
        max: MaxWidth,
        shiftDp: Float,
        wantLeft: Float,
        wantRight: Float
    ): Float {
        val wanted = maxOf(baseDp / 2f, wantLeft - shiftDp, wantRight + shiftDp)
        val cap = maxOf(baseDp / 2f, minOf(max.leftDp, max.rightDp))
        return minOf(wanted, cap)
    }

    const val MEDIA_ICON_SIZE_DP = 14f
    const val MEDIA_ICON_GAP_DP = 4f
    const val MEDIA_ICON_DP = MEDIA_ICON_SIZE_DP + MEDIA_ICON_GAP_DP

    const val ARTIST_GAP_DP = SLOT_PAIR_GAP_DP

    /**
     * Width of a song's value side: artist + gap + visualiser. [leadGapDp] is the gap before the artist
     * when nothing else spaces it (centre camera, from the hole); side cameras add their own gap so pass 0.
     * Without an artist it's just [valueDp].
     */
    fun valueSideDp(valueDp: Float, artistDp: Float, leadGapDp: Float = 0f): Float =
        if (artistDp > 0f) leadGapDp + artistDp + ARTIST_GAP_DP + valueDp else valueDp

    fun artistMaxDp(valueRoomDp: Float, valueDp: Float, leadGapDp: Float = 0f): Float =
        (valueRoomDp - leadGapDp - ARTIST_GAP_DP - valueDp).coerceAtLeast(0f)

    /**
     * Side camera: room for the artist in a pill [widthDp] wide. The title yields first, so the artist
     * gets whatever is left after glyph, gaps, end padding and visualiser, and the title gets none.
     * Same maths [fitSide] sizes the pill with. [gapDp] is the side camera's own gap, or the settled
     * pill's for a centred landscape classic pill ([fitClassic]).
     */
    fun sideArtistMaxDp(
        widthDp: Float,
        glyphFromCameraDp: Float,
        hasTitle: Boolean,
        valueDp: Float,
        gapDp: Float = SideCamera.PAIR_GAP_DP
    ): Float {
        val fixed = glyphFromCameraDp + SLOT_GLYPH_SIZE_DP + (if (hasTitle) SLOT_PAIR_GAP_DP else 0f)
        return artistMaxDp(widthDp - fixed - gapDp - SLOT_END_PADDING_DP, valueDp)
    }

    fun splitRightFixedDp(hasTitle: Boolean): Float =
        if (hasTitle) SLOT_PAIR_GAP_DP + SLOT_END_PADDING_DP else 0f

    fun splitMessageMaxDp(leftRoomDp: Float, mediaIconDp: Float = 0f): Float =
        (leftRoomDp - SLOT_START_PADDING_DP - SLOT_GLYPH_SIZE_DP - SLOT_PAIR_GAP_DP - mediaIconDp.coerceAtLeast(0f) -
            SLOT_PAIR_GAP_DP).coerceAtLeast(0f)

    /** Hole centre relative to pill centre. The pill grows about its centre so this stays valid while growing. */
    fun cameraShiftDp(cameraCentreInPillDp: Float?, pillWidthDp: Float): Float =
        if (cameraCentreInPillDp == null) 0f else cameraCentreInPillDp - pillWidthDp / 2f

    data class Rooms(val leftDp: Float, val rightDp: Float)

    fun rooms(widthDp: Float, cameraGapDp: Float, shiftDp: Float): Rooms = Rooms(
        (widthDp / 2f + shiftDp - cameraGapDp / 2f).coerceAtLeast(0f),
        (widthDp / 2f - shiftDp - cameraGapDp / 2f).coerceAtLeast(0f)
    )

    fun revealAlpha(roomDp: Float, needDp: Float): Float = (1f + (roomDp - needDp) / REVEAL_DP).coerceIn(0f, 1f)

    private const val REVEAL_DP = 8f

    private const val FOLLOW_FROM_PROGRESS = 0.95f

    fun followsFitChange(progress: Float): Boolean = progress >= FOLLOW_FROM_PROGRESS

    /**
     * Landscape classic, no hole: glyph + title from the start edge, value at the end edge, laid out
     * like the settled pill ([gapDp] comes from [LandscapeClassicPulse.centreGapDp]). Unlike [fit], the
     * sides can differ in width. Short content keeps the settled width. Grows about its centre.
     */
    fun fitClassic(
        baseDp: Float,
        gapDp: Float,
        titleDp: Float,
        valueDp: Float,
        maxDp: Float,
        messageDp: Float = 0f,
        mediaIconDp: Float = 0f
    ): Fit {
        val body = sideBodyDp(titleDp, messageDp, mediaIconDp)
        val fixedLeft = SLOT_START_PADDING_DP + SLOT_GLYPH_SIZE_DP + (if (body > 0f) SLOT_PAIR_GAP_DP else 0f)
        val tail = (if (valueDp > 0f) gapDp.coerceAtLeast(0f) + valueDp else 0f) + SLOT_END_PADDING_DP
        val width = (fixedLeft + body + tail).coerceIn(baseDp, maxOf(baseDp, maxDp))
        return Fit(width, sideTextRooms(width - fixedLeft - tail, titleDp, messageBlockDp(messageDp, mediaIconDp)).titleDp)
    }

    /**
     * Side camera: everything sits on the roomy side and the pill grows away from the camera.
     * [glyphFromCameraDp] = [SideCamera.glyphStartFromCameraDp].
     */
    fun fitSide(
        baseDp: Float,
        glyphFromCameraDp: Float,
        titleDp: Float,
        valueDp: Float,
        maxDp: Float,
        messageDp: Float = 0f,
        mediaIconDp: Float = 0f
    ): Fit {
        val body = sideBodyDp(titleDp, messageDp, mediaIconDp)
        val fixed = glyphFromCameraDp + SLOT_GLYPH_SIZE_DP + (if (body > 0f) SLOT_PAIR_GAP_DP else 0f)
        val tail = (if (valueDp > 0f) SideCamera.PAIR_GAP_DP + valueDp else 0f) + SLOT_END_PADDING_DP
        val width = (fixed + body + tail).coerceIn(baseDp, maxOf(baseDp, maxDp))
        return Fit(width, sideTextRooms(width - fixed - tail, titleDp, messageBlockDp(messageDp, mediaIconDp)).titleDp)
    }

    fun sideBodyDp(titleDp: Float, messageDp: Float, mediaIconDp: Float = 0f): Float {
        val message = messageBlockDp(messageDp, mediaIconDp)
        return titleDp + (if (titleDp > 0f && message > 0f) SLOT_PAIR_GAP_DP else 0f) + message
    }

    fun messageBlockDp(messageDp: Float, mediaIconDp: Float = 0f): Float =
        if (messageDp > 0f || mediaIconDp > 0f) mediaIconDp.coerceAtLeast(0f) + messageDp else 0f

    data class TextRooms(val titleDp: Float, val messageDp: Float)

    /**
     * Splits the room after the glyph between title and message. If both fit, each keeps its own length.
     * If not, the title only gets more than [TITLE_ROOM_SHARE] of the room when the message is short;
     * otherwise the message takes the rest and scrolls. No message: the title gets everything.
     */
    fun sideTextRooms(roomDp: Float, titleDp: Float, messageBlockDp: Float): TextRooms {
        val room = roomDp.coerceAtLeast(0f)
        if (messageBlockDp <= 0f) return TextRooms(room, 0f)
        if (titleDp <= 0f) return TextRooms(0f, room)
        val gap = SLOT_PAIR_GAP_DP
        if (titleDp + gap + messageBlockDp <= room) return TextRooms(titleDp, room - titleDp - gap)
        val title = minOf(titleDp, maxOf(room * TITLE_ROOM_SHARE, room - gap - messageBlockDp)).coerceAtLeast(0f)
        return TextRooms(title, (room - gap - title).coerceAtLeast(0f))
    }

    private const val TITLE_ROOM_SHARE = 0.4f

    /**
     * Widest a pulse can get. Side camera: the camera-side edge stays put and the pill grows toward
     * the bubble, up to the status bar reserve. Centre camera grows both ways, see [centredMaxWidth].
     * The bubble rides out with the growing edge, so its span has to stay free as well, unless it sits
     * on the fixed edge ([PulseBubble.onFixedSide]).
     */
    fun sideMaxWidthDp(
        side: CameraSide,
        screenWidthDp: Float,
        pillLeftDp: Float,
        settledWidthDp: Float,
        bubbleSpanDp: Float = 0f,
        bubbleOnLeft: Boolean = false
    ): Float {
        val span = if (PulseBubble.onFixedSide(side, bubbleOnLeft)) 0f else bubbleSpanDp
        return when (side) {
            CameraSide.Left -> screenWidthDp - SIDE_EDGE_RESERVE_DP - pillLeftDp - span
            CameraSide.Right -> pillLeftDp + settledWidthDp - SIDE_EDGE_RESERVE_DP - span
            CameraSide.Centre -> centredMaxWidth(
                screenWidthDp, pillLeftDp + settledWidthDp / 2f, bubbleSpanDp, bubbleOnLeft
            ).symmetricWidthDp
        }.coerceAtLeast(0f)
    }

    fun maxWidth(
        side: CameraSide,
        screenWidthDp: Float,
        pillLeftDp: Float,
        settledWidthDp: Float,
        bubbleSpanDp: Float = 0f,
        bubbleOnLeft: Boolean = false,
        rtl: Boolean = false
    ): MaxWidth =
        if (side == CameraSide.Centre) {
            centredMaxWidth(screenWidthDp, pillLeftDp + settledWidthDp / 2f, bubbleSpanDp, bubbleOnLeft, rtl)
        } else {
            MaxWidth.symmetric(sideMaxWidthDp(side, screenWidthDp, pillLeftDp, settledWidthDp, bubbleSpanDp, bubbleOnLeft))
        }

    /**
     * Pill growing from its own centre (centre camera, notch mode). Each side has its own reserve
     * (clock / status icons), swapped in RTL. The bubble sits outside the growing edge, so its span
     * comes out of that side's room.
     */
    fun centredMaxWidth(
        screenWidthDp: Float,
        centreDp: Float,
        bubbleSpanDp: Float,
        bubbleOnLeft: Boolean,
        rtl: Boolean = false
    ): MaxWidth {
        val reserve = edgeReserves(rtl)
        return MaxWidth(
            leftDp = (centreDp - reserve.leftDp - if (bubbleOnLeft) bubbleSpanDp else 0f).coerceAtLeast(0f),
            rightDp = (screenWidthDp - centreDp - reserve.rightDp - if (bubbleOnLeft) 0f else bubbleSpanDp)
                .coerceAtLeast(0f)
        )
    }

    // How far the progress line is inset from each side. The bottom corners curve in, so a line a few dp
    // above the bottom edge must start past where the curve reaches that height. Notch pills have flat
    // tops and corners up to full height, normal pills are fully round.
    fun lineInsetDp(heightDp: Float, cornerDp: Float, notch: Boolean, bottomDp: Float, minDp: Float): Float {
        val radius = cornerDp.coerceIn(0f, if (notch) heightDp else heightDp / 2f)
        val curve = if (radius <= bottomDp) 0f else {
            val dy = radius - bottomDp
            radius - kotlin.math.sqrt((radius * radius - dy * dy).coerceAtLeast(0f))
        }
        return maxOf(minDp, heightDp * 0.4f, curve + LINE_CURVE_MARGIN_DP)
    }

    private const val LINE_CURVE_MARGIN_DP = 4f

    fun equivalentPulse(extraDp: Float, baseDp: Float, fraction: Float, progress: Float): Float {
        if (baseDp <= 0f || fraction <= 0f) return 0f
        return extraDp.coerceAtLeast(0f) * progress.coerceAtLeast(0f) / (baseDp * fraction)
    }
}

// Short strings for the value slot. Lives here so the pulse can size itself for exactly what the slot draws.
object PulseValueText {
    private val DISTANCE = Regex("""(\d+(?:\.\d+)?)\s*(?:m|km|ft|mi|miles?|meters?)\b""", RegexOption.IGNORE_CASE)
    private val MINUTES = Regex("""(\d+)\s*(?:mins?|minutes?|min|m)\b""", RegexOption.IGNORE_CASE)

    const val DISTANCE_FALLBACK = "In 200 m"

    fun distance(title: String, text: String): String = DISTANCE.find("$title $text")?.value ?: DISTANCE_FALLBACK

    fun eta(title: String, text: String): String {
        val joined = "$title $text"
        MINUTES.find(joined)?.let { return "${it.groupValues[1]} min" }
        return if (joined.lowercase().contains("arrived")) "Arrived" else "Active"
    }

    fun hotspot(count: Int?): String = when (count) {
        // if no count from device, it dislays on
        null -> "On"
        1 -> "1 device"
        else -> "$count devices"
    }
}

// Text that overflows the pulse scrolls once, start to end, then sits. Big overflows scroll faster so one
// long string doesn't hog the pulse; the pulse stays up for as long as the pass takes.
object PulseScroll {
    const val BASE_DP_PER_S = 30f
    const val FAST_DP_PER_S = 48f

    const val FAST_FROM_DP = 60f
    const val FAST_FULL_DP = 300f

    const val START_DELAY_MS = 700L

    const val END_PAUSE_MS = 1_000L

    fun velocityDpPerSec(overflowDp: Float): Float {
        val t = ((overflowDp - FAST_FROM_DP) / (FAST_FULL_DP - FAST_FROM_DP)).coerceIn(0f, 1f)
        return BASE_DP_PER_S + (FAST_DP_PER_S - BASE_DP_PER_S) * t
    }

    fun scrollMs(overflowDp: Float): Long =
        if (overflowDp <= 0f) 0L else (overflowDp / velocityDpPerSec(overflowDp) * 1000f).toLong()

    fun remainingMs(overflowDp: Float): Long =
        if (overflowDp <= 0f) 0L else scrollMs(overflowDp) + END_PAUSE_MS
}
