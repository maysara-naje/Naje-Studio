package com.qelva.naje

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Lucide icons (ISC, lucide-react 0.546.0 — the exact set the web app renders), converted path-for-path so stroke weight,
 *  caps and corners match the website. Generated from node_modules/lucide-react; tint via Icon(tint=…). */
fun lu(name: String, vararg d: String, sw: Float = 2f): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    d.forEach { addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = sw, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) } }.build()
fun luFill(name: String, vb: Float, vararg d: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, vb, vb).apply {
    d.forEach { addPath(addPathNodes(it), fill = SolidColor(Color.Black)) } }.build()

val LuPanelRight: ImageVector by lazy { lu("panel-right", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M15 3v18") }
val LuEllipsisVertical: ImageVector by lazy { lu("ellipsis-vertical", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0", "M11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0") }
val LuGhost: ImageVector by lazy { lu("ghost", "M9 10h.01", "M15 10h.01", "M12 2a8 8 0 0 0-8 8v12l3-3 2.5 2.5L12 19l2.5 2.5L17 19l3 3V10a8 8 0 0 0-8-8z") }
val LuFileText: ImageVector by lazy { lu("file-text", "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z", "M14 2v4a2 2 0 0 0 2 2h4", "M10 9H8", "M16 13H8", "M16 17H8") }
val LuLayoutGrid: ImageVector by lazy { lu("layout-grid", "M4 3H9A1 1 0 0 1 10 4V9A1 1 0 0 1 9 10H4A1 1 0 0 1 3 9V4A1 1 0 0 1 4 3z", "M15 3H20A1 1 0 0 1 21 4V9A1 1 0 0 1 20 10H15A1 1 0 0 1 14 9V4A1 1 0 0 1 15 3z", "M15 14H20A1 1 0 0 1 21 15V20A1 1 0 0 1 20 21H15A1 1 0 0 1 14 20V15A1 1 0 0 1 15 14z", "M4 14H9A1 1 0 0 1 10 15V20A1 1 0 0 1 9 21H4A1 1 0 0 1 3 20V15A1 1 0 0 1 4 14z") }
val LuSparkles: ImageVector by lazy { lu("sparkles", "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0-1.594 1.594l-1.051 5.558a1 1 0 0 1-1.966 0l-1.051-5.558a2 2 0 0 0-1.594-1.594l-5.558-1.051a1 1 0 0 1 0-1.966l5.558-1.051a2 2 0 0 0 1.594-1.594z", "M20 2v4", "M22 4h-4", "M2 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0") }
val LuWandSparkles: ImageVector by lazy { lu("wand-sparkles", "m21.64 3.64-1.28-1.28a1.21 1.21 0 0 0-1.72 0L2.36 18.64a1.21 1.21 0 0 0 0 1.72l1.28 1.28a1.2 1.2 0 0 0 1.72 0L21.64 5.36a1.2 1.2 0 0 0 0-1.72", "m14 7 3 3", "M5 6v4", "M19 14v4", "M10 2v2", "M7 8H3", "M21 16h-4", "M11 3H9") }
val LuTrendingUp: ImageVector by lazy { lu("trending-up", "M16 7h6v6", "m22 7-8.5 8.5-5-5L2 17") }
val LuChartColumn: ImageVector by lazy { lu("chart-column", "M3 3v16a2 2 0 0 0 2 2h16", "M18 17V9", "M13 17V5", "M8 17v-3") }
/** web NajePersonalityIcon (TextChatPanel): persona contour, split line, inner and awake eyes, harmony arc. */
val LuNajePerson: ImageVector by lazy { lu("naje-person", "M3.5 10.5C3.5 6.4 7.3 3 12 3s8.5 3.4 8.5 7.5c0 4.2-3.3 7.8-7.5 8.4V21h-2v-2.1c-4.2-.6-7.5-4.2-7.5-8.4z", "M12 3v16", "M6.8 10c.8-.9 1.8-.9 2.6 0", "M13.8 9.8a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0", "M9 14.5c1.7 1.1 4.3 1.1 6 0") }
val LuPlus: ImageVector by lazy { lu("plus", "M5 12h14", "M12 5v14") }
val LuShieldCheck: ImageVector by lazy { lu("shield-check", "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z", "m9 12 2 2 4-4") }
val LuPlug: ImageVector by lazy { lu("plug", "M12 22v-5", "M9 8V2", "M15 8V2", "M18 8v5a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V8Z") }
val LuMic: ImageVector by lazy { lu("mic", "M12 19v3", "M19 10v2a7 7 0 0 1-14 0v-2", "M12 2H12A3 3 0 0 1 15 5V12A3 3 0 0 1 12 15H12A3 3 0 0 1 9 12V5A3 3 0 0 1 12 2z") }
val LuArrowUp: ImageVector by lazy { lu("arrow-up", "m5 12 7-7 7 7", "M12 19V5") }
val LuCopy: ImageVector by lazy { lu("copy", "M10 8H20A2 2 0 0 1 22 10V20A2 2 0 0 1 20 22H10A2 2 0 0 1 8 20V10A2 2 0 0 1 10 8z", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2") }
val LuCheck: ImageVector by lazy { lu("check", "M20 6 9 17l-5-5") }
val LuThumbsUp: ImageVector by lazy { lu("thumbs-up", "M7 10v12", "M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z") }
val LuThumbsDown: ImageVector by lazy { lu("thumbs-down", "M17 14V2", "M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z") }
val LuVolume2: ImageVector by lazy { lu("volume-2", "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z", "M16 9a5 5 0 0 1 0 6", "M19.364 18.364a9 9 0 0 0 0-12.728") }
val LuSquare: ImageVector by lazy { lu("square", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z") }
val LuShare2: ImageVector by lazy { lu("share-2", "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M15 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M8.59 13.51L15.42 17.49", "M15.41 6.51L8.59 10.49") }
val LuRefreshCw: ImageVector by lazy { lu("refresh-cw", "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5", "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16", "M8 16H3v5") }
val LuGlobe: ImageVector by lazy { lu("globe", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0", "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20") }
val LuStar: ImageVector by lazy { lu("star", "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z") }
val LuChevronLeft: ImageVector by lazy { lu("chevron-left", "m15 18-6-6 6-6") }
val LuChevronRight: ImageVector by lazy { lu("chevron-right", "m9 18 6-6-6-6") }
val LuChevronDown: ImageVector by lazy { lu("chevron-down", "m6 9 6 6 6-6") }
val LuPencil: ImageVector by lazy { lu("pencil", "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z", "m15 5 4 4") }
val LuPin: ImageVector by lazy { lu("pin", "M12 17v5", "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z") }
val LuFolderPlus: ImageVector by lazy { lu("folder-plus", "M12 10v6", "M9 13h6", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z") }
val LuHouse: ImageVector by lazy { lu("house", "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8", "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z") }
val LuTrash2: ImageVector by lazy { lu("trash-2", "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2") }
val LuX: ImageVector by lazy { lu("x", "M18 6 6 18", "m6 6 12 12") }
val LuFolder: ImageVector by lazy { lu("folder", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z") }
val LuImage: ImageVector by lazy { lu("image", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0", "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21") }
val LuFilm: ImageVector by lazy { lu("film", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M7 3v18", "M3 7.5h4", "M3 12h18", "M3 16.5h4", "M17 3v18", "M17 7.5h4", "M17 16.5h4") }
val LuUser: ImageVector by lazy { lu("user", "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2", "M8 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0") }
val LuPaperclip: ImageVector by lazy { lu("paperclip", "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0 8.485 8.485l8.379-8.551") }
val LuCamera: ImageVector by lazy { lu("camera", "M13.997 4a2 2 0 0 1 1.76 1.05l.486.9A2 2 0 0 0 18.003 7H20a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1.997a2 2 0 0 0 1.759-1.048l.489-.904A2 2 0 0 1 10.004 4z", "M9 13a3 3 0 1 0 6 0a3 3 0 1 0 -6 0") }
val LuMonitor: ImageVector by lazy { lu("monitor", "M4 3H20A2 2 0 0 1 22 5V15A2 2 0 0 1 20 17H4A2 2 0 0 1 2 15V5A2 2 0 0 1 4 3z", "M8 21L16 21", "M12 17L12 21") }

/** Web header "New chat" (Chat.tsx custom square-pen, stroke 1.9). */
val LuNewChat: ImageVector by lazy { lu("new-chat", "M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7", "M18.375 2.625a1 1 0 0 1 3 3l-9.013 9.014a2 2 0 0 1-.853.505l-2.873.84a.5.5 0 0 1-.62-.62l.84-2.873a2 2 0 0 1 .506-.852z", sw = 1.9f) }
/** Message menu "Start new chat from this message" (MessageBubble.tsx custom split, stroke 2.1). */
val LuBranch: ImageVector by lazy { lu("branch", "M21 12H13L7 6H3", "M6 3L3 6L6 9", "M11 14L7 18H3", "M6 15L3 18L6 21", sw = 2.1f) }
val LuArrowUpBold: ImageVector by lazy { lu("arrow-up-b", "m5 12 7-7 7 7", "M12 19V5", sw = 2.5f) }
/** NajeCallWaveIcon (NajeLiveCallOverlay.tsx). */
val NajeCallWave: ImageVector by lazy { luFill("call-wave", 24f, "M3.15 12a1.35 1.35 0 1 0 2.7 0a1.35 1.35 0 1 0 -2.7 0z", "M8.6 7.5a1.1 1.1 0 0 1 1.1 1.1v6.8a1.1 1.1 0 0 1 -2.2 0v-6.8a1.1 1.1 0 0 1 1.1 -1.1z", "M12 4.5a1.1 1.1 0 0 1 1.1 1.1v12.8a1.1 1.1 0 0 1 -2.2 0v-12.8a1.1 1.1 0 0 1 1.1 -1.1z", "M15.4 8.5a1.1 1.1 0 0 1 1.1 1.1v4.8a1.1 1.1 0 0 1 -2.2 0v-4.8a1.1 1.1 0 0 1 1.1 -1.1z", "M18.15 12a1.35 1.35 0 1 0 2.7 0a1.35 1.35 0 1 0 -2.7 0z") }
/** Web header "Temporary chat" ghost (Chat.tsx, 36 viewBox, filled; eyes punched out). */
val NajeGhost: ImageVector by lazy { ImageVector.Builder("ghost", 24.dp, 24.dp, 36f, 36f).apply {
    addPath(addPathNodes("M18 5C11.925 5 7 9.925 7 16V29.5C7 30.6 7.9 31.5 9 31.5C9.7 31.5 10.3 31.1 10.7 30.5L12.5 28L14.3 30.5C14.7 31.1 15.3 31.5 16 31.5C16.7 31.5 17.3 31.1 17.7 30.5L18 30.1L18.3 30.5C18.7 31.1 19.3 31.5 20 31.5C20.7 31.5 21.3 31.1 21.7 30.5L23.5 28L25.3 30.5C25.7 31.1 26.3 31.5 27 31.5C28.1 31.5 29 30.6 29 29.5V16C29 9.925 24.075 5 18 5Z" +
        "M12.2 16.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M20.2 16.5a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z"), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) }.build() }
val LuHistory: ImageVector by lazy { lu("history", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5", "M12 7v5l4 2") }
val LuUndo2: ImageVector by lazy { lu("undo-2", "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5a5.5 5.5 0 0 1-5.5 5.5H11") }
val LuScan: ImageVector by lazy { lu("scan", "M3 7V5a2 2 0 0 1 2-2h2", "M17 3h2a2 2 0 0 1 2 2v2", "M21 17v2a2 2 0 0 1-2 2h-2", "M7 21H5a2 2 0 0 1-2-2v-2") }
val LuColumns2: ImageVector by lazy { lu("columns-2", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M12 3v18") }
val LuCoins: ImageVector by lazy { lu("coins", "M2 8a6 6 0 1 0 12 0a6 6 0 1 0 -12 0", "M18.09 10.37A6 6 0 1 1 10.34 18", "M7 6h1v4", "m16.71 13.88.7.71-2.82 2.82") }
val LuPalette: ImageVector by lazy { lu("palette", "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z", "M13 6.5a.5.5 0 1 0 1 0a.5.5 0 1 0 -1 0", "M17 10.5a.5.5 0 1 0 1 0a.5.5 0 1 0 -1 0", "M6 12.5a.5.5 0 1 0 1 0a.5.5 0 1 0 -1 0", "M8 7.5a.5.5 0 1 0 1 0a.5.5 0 1 0 -1 0") }
val LuDownload: ImageVector by lazy { lu("download", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5") }

// Naje Build header / empty state (web Chat.tsx type 'ui' + UiChatPanel.tsx, naje-qv e5666ac).
val LuHammer: ImageVector by lazy { lu("hammer", "m15 12-9.373 9.373a1 1 0 0 1-3.001-3L12 9", "m18 15 4-4", "m21.5 11.5-1.914-1.914A2 2 0 0 1 19 8.172v-.344a2 2 0 0 0-.586-1.414l-1.657-1.657A6 6 0 0 0 12.516 3H9l1.243 1.243A6 6 0 0 1 12 8.485V10l2 2h1.172a2 2 0 0 1 1.414.586L18.5 14.5") }
val LuEye: ImageVector by lazy { lu("eye", "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0") }
val LuCode2: ImageVector by lazy { lu("code-xml", "m18 16 4-4-4-4", "m6 8-4 4 4 4", "m14.5 4-5 16") }
val LuMessageSquare: ImageVector by lazy { lu("message-square", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z") }
val LuSettings: ImageVector by lazy { lu("settings", "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0") }

val LuLink: ImageVector by lazy { lu("link", "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71", "M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71") }
val LuLayers: ImageVector by lazy { lu("layers", "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z", "M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17") }
val LuFileCode: ImageVector by lazy { lu("file-code", "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "m10 13-2 2 2 2", "m14 17 2-2-2-2") }
val LuSmartphone: ImageVector by lazy { lu("smartphone", "M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3z", "M12 18h.01") }
val LuTablet: ImageVector by lazy { lu("tablet", "M6 2H18A2 2 0 0 1 20 4V20A2 2 0 0 1 18 22H6A2 2 0 0 1 4 20V4A2 2 0 0 1 6 2z", "M12 18h.01") }
val LuMaximize: ImageVector by lazy { lu("maximize", "M8 3H5a2 2 0 0 0-2 2v3", "M21 8V5a2 2 0 0 0-2-2h-3", "M3 16v3a2 2 0 0 0 2 2h3", "M16 21h3a2 2 0 0 0 2-2v-3") }
val LuRotateCw: ImageVector by lazy { lu("rotate-cw", "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8", "M21 3v5h-5") }

// AI Studio v7 prompt starters (TextChatPanel PROMPT_STARTERS icons).
val LuBox: ImageVector by lazy { lu("box", "M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z", "m3.3 7 8.7 5 8.7-5", "M12 22V12") }
val LuFlaskConical: ImageVector by lazy { lu("flask-conical", "M14 2v6a2 2 0 0 0 .245.96l5.51 10.08A2 2 0 0 1 18 22H6a2 2 0 0 1-1.755-2.96l5.51-10.08A2 2 0 0 0 10 8V2", "M6.453 15h11.094", "M8.5 2h7") }
val LuSlidersVertical: ImageVector by lazy { lu("sliders-vertical", "M10 8h4", "M12 21v-9", "M12 8V3", "M17 16h4", "M19 12V3", "M19 21v-5", "M3 14h4", "M5 10V3", "M5 21v-7") }
val LuGamepad2: ImageVector by lazy { lu("gamepad-2", "M6 11h4", "M8 9v4", "M15 12h.01", "M18 10h.01", "M17.32 5H6.68a4 4 0 0 0-3.978 3.59c-.006.052-.01.101-.017.152C2.604 9.416 2 14.456 2 16a3 3 0 0 0 3 3c1 0 1.5-.5 2-1l1.414-1.414A2 2 0 0 1 9.828 16h4.344a2 2 0 0 1 1.414.586L17 18c.5.5 1 1 2 1a3 3 0 0 0 3-3c0-1.545-.604-6.584-.685-7.258-.007-.05-.011-.1-.017-.151A4 4 0 0 0 17.32 5z") }
val LuCompass: ImageVector by lazy { lu("compass", "m16.24 7.76-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0") }
val LuUsers: ImageVector by lazy { lu("users", "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2", "M16 3.128a4 4 0 0 1 0 7.744", "M22 21v-2a4 4 0 0 0-3-3.87", "M5 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0") }
