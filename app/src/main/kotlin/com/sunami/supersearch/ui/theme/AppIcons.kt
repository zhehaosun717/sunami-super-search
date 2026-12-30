package com.sunami.supersearch.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

/**
 * Lightweight on-demand Material icons replacing `androidx.compose.material:material-icons-extended`.
 * Contains only the 37 vector glyphs actually used by Sunami Super Search.
 */
object AppIcons {

    private inline fun materialVector(
        name: String,
        autoMirror: Boolean = false,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror,
        ).apply(block).build()
    }

    private inline fun ImageVector.Builder.vectorPath(
        fillAlpha: Float = 1f,
        strokeAlpha: Float = 1f,
        pathFillType: PathFillType = PathFillType.NonZero,
        pathBuilder: PathBuilder.() -> Unit,
    ) {
        addPath(
            pathData = PathBuilder().apply(pathBuilder).nodes,
            pathFillType = pathFillType,
            fill = SolidColor(Color.Black),
            fillAlpha = fillAlpha,
            stroke = null,
            strokeAlpha = strokeAlpha,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
        )
    }

    private var _acUnit: ImageVector? = null
    val AcUnit: ImageVector
        get() {
            _acUnit?.let { return it }
            return materialVector(name = "Filled.AcUnit") {
                vectorPath {
                    moveTo(22.0f, 11.0f)
                    horizontalLineToRelative(-4.17f)
                    lineToRelative(3.24f, -3.24f)
                    lineToRelative(-1.41f, -1.42f)
                    lineTo(15.0f, 11.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(9.0f)
                    lineToRelative(4.66f, -4.66f)
                    lineToRelative(-1.42f, -1.41f)
                    lineTo(13.0f, 6.17f)
                    verticalLineTo(2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(4.17f)
                    lineTo(7.76f, 2.93f)
                    lineTo(6.34f, 4.34f)
                    lineTo(11.0f, 9.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(9.0f)
                    lineTo(4.34f, 6.34f)
                    lineTo(2.93f, 7.76f)
                    lineTo(6.17f, 11.0f)
                    horizontalLineTo(2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(4.17f)
                    lineToRelative(-3.24f, 3.24f)
                    lineToRelative(1.41f, 1.42f)
                    lineTo(9.0f, 13.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    lineToRelative(-4.66f, 4.66f)
                    lineToRelative(1.42f, 1.41f)
                    lineTo(11.0f, 17.83f)
                    verticalLineTo(22.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-4.17f)
                    lineToRelative(3.24f, 3.24f)
                    lineToRelative(1.42f, -1.41f)
                    lineTo(13.0f, 15.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    lineToRelative(4.66f, 4.66f)
                    lineToRelative(1.41f, -1.42f)
                    lineTo(17.83f, 13.0f)
                    horizontalLineTo(22.0f)
                    close()
                }
            }.also { _acUnit = it }
        }

    private var _add: ImageVector? = null
    val Add: ImageVector
        get() {
            _add?.let { return it }
            return materialVector(name = "Filled.Add") {
                vectorPath {
                    moveTo(19.0f, 13.0f)
                    horizontalLineToRelative(-6.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }.also { _add = it }
        }

    private var _arrowBack: ImageVector? = null
    val ArrowBack: ImageVector
        get() {
            _arrowBack?.let { return it }
            return materialVector(name = "AutoMirrored.Filled.ArrowBack", autoMirror = true) {
                vectorPath {
                    moveTo(20.0f, 11.0f)
                    horizontalLineTo(7.83f)
                    lineToRelative(5.59f, -5.59f)
                    lineTo(12.0f, 4.0f)
                    lineToRelative(-8.0f, 8.0f)
                    lineToRelative(8.0f, 8.0f)
                    lineToRelative(1.41f, -1.41f)
                    lineTo(7.83f, 13.0f)
                    horizontalLineTo(20.0f)
                    verticalLineToRelative(-2.0f)
                    close()
                }
            }.also { _arrowBack = it }
        }

    private var _arrowDownward: ImageVector? = null
    val ArrowDownward: ImageVector
        get() {
            _arrowDownward?.let { return it }
            return materialVector(name = "Filled.ArrowDownward") {
                vectorPath {
                    moveTo(20.0f, 12.0f)
                    lineToRelative(-1.41f, -1.41f)
                    lineTo(13.0f, 16.17f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(12.17f)
                    lineToRelative(-5.58f, -5.59f)
                    lineTo(4.0f, 12.0f)
                    lineToRelative(8.0f, 8.0f)
                    lineToRelative(8.0f, -8.0f)
                    close()
                }
            }.also { _arrowDownward = it }
        }

    private var _arrowUpward: ImageVector? = null
    val ArrowUpward: ImageVector
        get() {
            _arrowUpward?.let { return it }
            return materialVector(name = "Filled.ArrowUpward") {
                vectorPath {
                    moveTo(4.0f, 12.0f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(11.0f, 7.83f)
                    verticalLineTo(20.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(7.83f)
                    lineToRelative(5.58f, 5.59f)
                    lineTo(20.0f, 12.0f)
                    lineToRelative(-8.0f, -8.0f)
                    lineToRelative(-8.0f, 8.0f)
                    close()
                }
            }.also { _arrowUpward = it }
        }

    private var _calculate: ImageVector? = null
    val Calculate: ImageVector
        get() {
            _calculate?.let { return it }
            return materialVector(name = "Filled.Calculate") {
                vectorPath {
                    moveTo(19.0f, 3.0f)
                    horizontalLineTo(5.0f)
                    curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(5.0f)
                    curveTo(21.0f, 3.9f, 20.1f, 3.0f, 19.0f, 3.0f)
                    close()
                    moveTo(13.03f, 7.06f)
                    lineTo(14.09f, 6.0f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(16.91f, 6.0f)
                    lineToRelative(1.06f, 1.06f)
                    lineToRelative(-1.41f, 1.41f)
                    lineToRelative(1.41f, 1.41f)
                    lineToRelative(-1.06f, 1.06f)
                    lineTo(15.5f, 9.54f)
                    lineToRelative(-1.41f, 1.41f)
                    lineToRelative(-1.06f, -1.06f)
                    lineToRelative(1.41f, -1.41f)
                    lineTo(13.03f, 7.06f)
                    close()
                    moveTo(6.25f, 7.72f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(1.5f)
                    horizontalLineToRelative(-5.0f)
                    verticalLineTo(7.72f)
                    close()
                    moveTo(11.5f, 16.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(8.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(-1.5f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(16.0f)
                    close()
                    moveTo(18.0f, 17.25f)
                    horizontalLineToRelative(-5.0f)
                    verticalLineToRelative(-1.5f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(17.25f)
                    close()
                    moveTo(18.0f, 14.75f)
                    horizontalLineToRelative(-5.0f)
                    verticalLineToRelative(-1.5f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(14.75f)
                    close()
                }
            }.also { _calculate = it }
        }

    private var _clear: ImageVector? = null
    val Clear: ImageVector
        get() {
            _clear?.let { return it }
            return materialVector(name = "Filled.Clear") {
                vectorPath {
                    moveTo(19.0f, 6.41f)
                    lineTo(17.59f, 5.0f)
                    lineTo(12.0f, 10.59f)
                    lineTo(6.41f, 5.0f)
                    lineTo(5.0f, 6.41f)
                    lineTo(10.59f, 12.0f)
                    lineTo(5.0f, 17.59f)
                    lineTo(6.41f, 19.0f)
                    lineTo(12.0f, 13.41f)
                    lineTo(17.59f, 19.0f)
                    lineTo(19.0f, 17.59f)
                    lineTo(13.41f, 12.0f)
                    close()
                }
            }.also { _clear = it }
        }

    private var _close: ImageVector? = null
    val Close: ImageVector
        get() {
            _close?.let { return it }
            return materialVector(name = "Filled.Close") {
                vectorPath {
                    moveTo(19.0f, 6.41f)
                    lineTo(17.59f, 5.0f)
                    lineTo(12.0f, 10.59f)
                    lineTo(6.41f, 5.0f)
                    lineTo(5.0f, 6.41f)
                    lineTo(10.59f, 12.0f)
                    lineTo(5.0f, 17.59f)
                    lineTo(6.41f, 19.0f)
                    lineTo(12.0f, 13.41f)
                    lineTo(17.59f, 19.0f)
                    lineTo(19.0f, 17.59f)
                    lineTo(13.41f, 12.0f)
                    close()
                }
            }.also { _close = it }
        }

    private var _contentCopy: ImageVector? = null
    val ContentCopy: ImageVector
        get() {
            _contentCopy?.let { return it }
            return materialVector(name = "Filled.ContentCopy") {
                vectorPath {
                    moveTo(16.0f, 1.0f)
                    lineTo(4.0f, 1.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(4.0f, 3.0f)
                    horizontalLineToRelative(12.0f)
                    lineTo(16.0f, 1.0f)
                    close()
                    moveTo(19.0f, 5.0f)
                    lineTo(8.0f, 5.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(11.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(21.0f, 7.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(19.0f, 21.0f)
                    lineTo(8.0f, 21.0f)
                    lineTo(8.0f, 7.0f)
                    horizontalLineToRelative(11.0f)
                    verticalLineToRelative(14.0f)
                    close()
                }
            }.also { _contentCopy = it }
        }

    private var _contentPaste: ImageVector? = null
    val ContentPaste: ImageVector
        get() {
            _contentPaste?.let { return it }
            return materialVector(name = "Filled.ContentPaste") {
                vectorPath {
                    moveTo(19.0f, 2.0f)
                    horizontalLineToRelative(-4.18f)
                    curveTo(14.4f, 0.84f, 13.3f, 0.0f, 12.0f, 0.0f)
                    curveToRelative(-1.3f, 0.0f, -2.4f, 0.84f, -2.82f, 2.0f)
                    lineTo(5.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(16.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(21.0f, 4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    close()
                    moveTo(19.0f, 20.0f)
                    lineTo(5.0f, 20.0f)
                    lineTo(5.0f, 4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(10.0f)
                    lineTo(17.0f, 4.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(16.0f)
                    close()
                }
            }.also { _contentPaste = it }
        }

    private var _delete: ImageVector? = null
    val Delete: ImageVector
        get() {
            _delete?.let { return it }
            return materialVector(name = "Filled.Delete") {
                vectorPath {
                    moveTo(6.0f, 19.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    horizontalLineTo(6.0f)
                    verticalLineToRelative(12.0f)
                    close()
                    moveTo(19.0f, 4.0f)
                    horizontalLineToRelative(-3.5f)
                    lineToRelative(-1.0f, -1.0f)
                    horizontalLineToRelative(-5.0f)
                    lineToRelative(-1.0f, 1.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(4.0f)
                    close()
                }
            }.also { _delete = it }
        }

    private var _deleteSweep: ImageVector? = null
    val DeleteSweep: ImageVector
        get() {
            _deleteSweep?.let { return it }
            return materialVector(name = "Filled.DeleteSweep") {
                vectorPath {
                    moveTo(15.0f, 16.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-4.0f)
                    close()
                    moveTo(15.0f, 8.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-7.0f)
                    close()
                    moveTo(15.0f, 12.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(-6.0f)
                    close()
                    moveTo(3.0f, 18.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(6.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(13.0f, 8.0f)
                    lineTo(3.0f, 8.0f)
                    verticalLineToRelative(10.0f)
                    close()
                    moveTo(14.0f, 5.0f)
                    horizontalLineToRelative(-3.0f)
                    lineToRelative(-1.0f, -1.0f)
                    lineTo(6.0f, 4.0f)
                    lineTo(5.0f, 5.0f)
                    lineTo(2.0f, 5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(12.0f)
                    close()
                }
            }.also { _deleteSweep = it }
        }

    private var _documentScanner: ImageVector? = null
    val DocumentScanner: ImageVector
        get() {
            _documentScanner?.let { return it }
            return materialVector(name = "Filled.DocumentScanner") {
                vectorPath {
                    moveTo(7.0f, 3.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineTo(2.0f)
                    verticalLineTo(1.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(3.0f)
                    close()
                    moveTo(22.0f, 6.0f)
                    verticalLineTo(1.0f)
                    horizontalLineToRelative(-5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineTo(22.0f)
                    close()
                    moveTo(7.0f, 21.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(2.0f)
                    verticalLineToRelative(5.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(21.0f)
                    close()
                    moveTo(20.0f, 18.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(-5.0f)
                    horizontalLineTo(20.0f)
                    close()
                    moveTo(19.0f, 18.0f)
                    curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
                    horizontalLineTo(7.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
                    horizontalLineToRelative(10.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
                    verticalLineTo(18.0f)
                    close()
                    moveTo(15.0f, 8.0f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(8.0f)
                    close()
                    moveTo(15.0f, 11.0f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(11.0f)
                    close()
                    moveTo(15.0f, 14.0f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(14.0f)
                    close()
                }
            }.also { _documentScanner = it }
        }

    private var _edit: ImageVector? = null
    val Edit: ImageVector
        get() {
            _edit?.let { return it }
            return materialVector(name = "Filled.Edit") {
                vectorPath {
                    moveTo(3.0f, 17.25f)
                    verticalLineTo(21.0f)
                    horizontalLineToRelative(3.75f)
                    lineTo(17.81f, 9.94f)
                    lineToRelative(-3.75f, -3.75f)
                    lineTo(3.0f, 17.25f)
                    close()
                    moveTo(20.71f, 7.04f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-2.34f, -2.34f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.83f, 1.83f)
                    lineToRelative(3.75f, 3.75f)
                    lineToRelative(1.83f, -1.83f)
                    close()
                }
            }.also { _edit = it }
        }

    private var _fileDownload: ImageVector? = null
    val FileDownload: ImageVector
        get() {
            _fileDownload?.let { return it }
            return materialVector(name = "Filled.FileDownload") {
                vectorPath {
                    moveTo(19.0f, 9.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineTo(3.0f)
                    horizontalLineTo(9.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineTo(5.0f)
                    lineToRelative(7.0f, 7.0f)
                    lineToRelative(7.0f, -7.0f)
                    close()
                    moveTo(5.0f, 18.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(5.0f)
                    close()
                }
            }.also { _fileDownload = it }
        }

    private var _fileUpload: ImageVector? = null
    val FileUpload: ImageVector
        get() {
            _fileUpload?.let { return it }
            return materialVector(name = "Filled.FileUpload") {
                vectorPath {
                    moveTo(9.0f, 16.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineToRelative(4.0f)
                    lineToRelative(-7.0f, -7.0f)
                    lineToRelative(-7.0f, 7.0f)
                    horizontalLineToRelative(4.0f)
                    close()
                    moveTo(5.0f, 18.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(5.0f, 20.0f)
                    close()
                }
            }.also { _fileUpload = it }
        }

    private var _flashOff: ImageVector? = null
    val FlashOff: ImageVector
        get() {
            _flashOff?.let { return it }
            return materialVector(name = "Filled.FlashOff") {
                vectorPath {
                    moveTo(3.27f, 3.0f)
                    lineTo(2.0f, 4.27f)
                    lineToRelative(5.0f, 5.0f)
                    verticalLineTo(13.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(9.0f)
                    lineToRelative(3.58f, -6.14f)
                    lineTo(17.73f, 20.0f)
                    lineTo(19.0f, 18.73f)
                    lineTo(3.27f, 3.0f)
                    close()
                    moveTo(17.0f, 10.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(4.0f, -8.0f)
                    horizontalLineTo(7.0f)
                    verticalLineToRelative(2.18f)
                    lineToRelative(8.46f, 8.46f)
                    lineTo(17.0f, 10.0f)
                    close()
                }
            }.also { _flashOff = it }
        }

    private var _flashOn: ImageVector? = null
    val FlashOn: ImageVector
        get() {
            _flashOn?.let { return it }
            return materialVector(name = "Filled.FlashOn") {
                vectorPath {
                    moveTo(7.0f, 2.0f)
                    verticalLineToRelative(11.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(9.0f)
                    lineToRelative(7.0f, -12.0f)
                    horizontalLineToRelative(-4.0f)
                    lineToRelative(4.0f, -8.0f)
                    close()
                }
            }.also { _flashOn = it }
        }

    private var _history: ImageVector? = null
    val History: ImageVector
        get() {
            _history?.let { return it }
            return materialVector(name = "Filled.History") {
                vectorPath {
                    moveTo(13.0f, 3.0f)
                    curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
                    lineTo(1.0f, 12.0f)
                    lineToRelative(3.89f, 3.89f)
                    lineToRelative(0.07f, 0.14f)
                    lineTo(9.0f, 12.0f)
                    lineTo(6.0f, 12.0f)
                    curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
                    reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
                    reflectiveCurveToRelative(-3.13f, 7.0f, -7.0f, 7.0f)
                    curveToRelative(-1.93f, 0.0f, -3.68f, -0.79f, -4.94f, -2.06f)
                    lineToRelative(-1.42f, 1.42f)
                    curveTo(8.27f, 19.99f, 10.51f, 21.0f, 13.0f, 21.0f)
                    curveToRelative(4.97f, 0.0f, 9.0f, -4.03f, 9.0f, -9.0f)
                    reflectiveCurveToRelative(-4.03f, -9.0f, -9.0f, -9.0f)
                    close()
                    moveTo(12.0f, 8.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(4.28f, 2.54f)
                    lineToRelative(0.72f, -1.21f)
                    lineToRelative(-3.5f, -2.08f)
                    lineTo(13.5f, 8.0f)
                    lineTo(12.0f, 8.0f)
                    close()
                }
            }.also { _history = it }
        }

    private var _info: ImageVector? = null
    val Info: ImageVector
        get() {
            _info?.let { return it }
            return materialVector(name = "Filled.Info") {
                vectorPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(13.0f, 17.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(6.0f)
                    close()
                    moveTo(13.0f, 9.0f)
                    horizontalLineToRelative(-2.0f)
                    lineTo(11.0f, 7.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }.also { _info = it }
        }

    private var _language: ImageVector? = null
    val Language: ImageVector
        get() {
            _language?.let { return it }
            return materialVector(name = "Filled.Language") {
                vectorPath {
                    moveTo(11.99f, 2.0f)
                    curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
                    curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
                    close()
                    moveTo(18.92f, 8.0f)
                    horizontalLineToRelative(-2.95f)
                    curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f)
                    curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f)
                    close()
                    moveTo(12.0f, 4.04f)
                    curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f)
                    horizontalLineToRelative(-3.82f)
                    curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f)
                    close()
                    moveTo(4.26f, 14.0f)
                    curveTo(4.1f, 13.36f, 4.0f, 12.69f, 4.0f, 12.0f)
                    reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2.0f)
                    horizontalLineToRelative(3.38f)
                    curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2.0f)
                    curveToRelative(0.0f, 0.68f, 0.06f, 1.34f, 0.14f, 2.0f)
                    lineTo(4.26f, 14.0f)
                    close()
                    moveTo(5.08f, 16.0f)
                    horizontalLineToRelative(2.95f)
                    curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f)
                    curveToRelative(-1.84f, -0.63f, -3.37f, -1.9f, -4.33f, -3.56f)
                    close()
                    moveTo(8.03f, 8.0f)
                    lineTo(5.08f, 8.0f)
                    curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f)
                    curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8.0f)
                    close()
                    moveTo(12.0f, 19.96f)
                    curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f)
                    horizontalLineToRelative(3.82f)
                    curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f)
                    close()
                    moveTo(14.34f, 14.0f)
                    lineTo(9.66f, 14.0f)
                    curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2.0f)
                    curveToRelative(0.0f, -0.68f, 0.07f, -1.35f, 0.16f, -2.0f)
                    horizontalLineToRelative(4.68f)
                    curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2.0f)
                    curveToRelative(0.0f, 0.68f, -0.07f, 1.34f, -0.16f, 2.0f)
                    close()
                    moveTo(14.59f, 19.56f)
                    curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
                    horizontalLineToRelative(2.95f)
                    curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f)
                    close()
                    moveTo(16.36f, 14.0f)
                    curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2.0f)
                    curveToRelative(0.0f, -0.68f, -0.06f, -1.34f, -0.14f, -2.0f)
                    horizontalLineToRelative(3.38f)
                    curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2.0f)
                    reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2.0f)
                    horizontalLineToRelative(-3.38f)
                    close()
                }
            }.also { _language = it }
        }

    private var _moreVert: ImageVector? = null
    val MoreVert: ImageVector
        get() {
            _moreVert?.let { return it }
            return materialVector(name = "Filled.MoreVert") {
                vectorPath {
                    moveTo(12.0f, 8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(12.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 16.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }.also { _moreVert = it }
        }

    private var _northWest: ImageVector? = null
    val NorthWest: ImageVector
        get() {
            _northWest?.let { return it }
            return materialVector(name = "Filled.NorthWest") {
                vectorPath {
                    moveTo(5.0f, 15.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(8.41f)
                    lineTo(18.59f, 20.0f)
                    lineTo(20.0f, 18.59f)
                    lineTo(8.41f, 7.0f)
                    horizontalLineTo(15.0f)
                    verticalLineTo(5.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(15.0f)
                    close()
                }
            }.also { _northWest = it }
        }

    private var _openInBrowser: ImageVector? = null
    val OpenInBrowser: ImageVector
        get() {
            _openInBrowser?.let { return it }
            return materialVector(name = "Filled.OpenInBrowser") {
                vectorPath {
                    moveTo(19.0f, 4.0f)
                    lineTo(5.0f, 4.0f)
                    curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(4.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(5.0f, 18.0f)
                    lineTo(5.0f, 8.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(10.0f)
                    horizontalLineToRelative(-4.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(21.0f, 6.0f)
                    curveToRelative(0.0f, -1.1f, -0.89f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 10.0f)
                    lineToRelative(-4.0f, 4.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-6.0f)
                    horizontalLineToRelative(3.0f)
                    lineToRelative(-4.0f, -4.0f)
                    close()
                }
            }.also { _openInBrowser = it }
        }

    private var _openInNew: ImageVector? = null
    val OpenInNew: ImageVector
        get() {
            _openInNew?.let { return it }
            return materialVector(name = "AutoMirrored.Filled.OpenInNew", autoMirror = true) {
                vectorPath {
                    moveTo(19.0f, 19.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineTo(3.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-7.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(7.0f)
                    close()
                    moveTo(14.0f, 3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(3.59f)
                    lineToRelative(-9.83f, 9.83f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(19.0f, 6.41f)
                    verticalLineTo(10.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(3.0f)
                    horizontalLineToRelative(-7.0f)
                    close()
                }
            }.also { _openInNew = it }
        }

    private var _photoLibrary: ImageVector? = null
    val PhotoLibrary: ImageVector
        get() {
            _photoLibrary?.let { return it }
            return materialVector(name = "Filled.PhotoLibrary") {
                vectorPath {
                    moveTo(22.0f, 16.0f)
                    lineTo(22.0f, 4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    lineTo(8.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    close()
                    moveTo(11.0f, 12.0f)
                    lineToRelative(2.03f, 2.71f)
                    lineTo(16.0f, 11.0f)
                    lineToRelative(4.0f, 5.0f)
                    lineTo(8.0f, 16.0f)
                    lineToRelative(3.0f, -4.0f)
                    close()
                    moveTo(2.0f, 6.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(4.0f, 20.0f)
                    lineTo(4.0f, 6.0f)
                    lineTo(2.0f, 6.0f)
                    close()
                }
            }.also { _photoLibrary = it }
        }

    private var _playArrow: ImageVector? = null
    val PlayArrow: ImageVector
        get() {
            _playArrow?.let { return it }
            return materialVector(name = "Filled.PlayArrow") {
                vectorPath {
                    moveTo(8.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    lineToRelative(11.0f, -7.0f)
                    close()
                }
            }.also { _playArrow = it }
        }

    private var _pushPin: ImageVector? = null
    val PushPin: ImageVector
        get() {
            _pushPin?.let { return it }
            return materialVector(name = "Filled.PushPin") {
                vectorPath(pathFillType = PathFillType.EvenOdd) {
                    moveTo(16.0f, 9.0f)
                    verticalLineTo(4.0f)
                    lineToRelative(1.0f, 0.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(0.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(7.0f)
                    curveTo(6.45f, 2.0f, 6.0f, 2.45f, 6.0f, 3.0f)
                    verticalLineToRelative(0.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    lineToRelative(1.0f, 0.0f)
                    verticalLineToRelative(5.0f)
                    curveToRelative(0.0f, 1.66f, -1.34f, 3.0f, -3.0f, 3.0f)
                    horizontalLineToRelative(0.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(5.97f)
                    verticalLineToRelative(7.0f)
                    lineToRelative(1.0f, 1.0f)
                    lineToRelative(1.0f, -1.0f)
                    verticalLineToRelative(-7.0f)
                    horizontalLineTo(19.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(0.0f)
                    curveTo(17.34f, 12.0f, 16.0f, 10.66f, 16.0f, 9.0f)
                    close()
                }
            }.also { _pushPin = it }
        }

    private var _qrCodeScanner: ImageVector? = null
    val QrCodeScanner: ImageVector
        get() {
            _qrCodeScanner?.let { return it }
            return materialVector(name = "Filled.QrCodeScanner") {
                vectorPath {
                    moveTo(9.5f, 6.5f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(9.5f)
                    moveTo(11.0f, 5.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(5.0f)
                    lineTo(11.0f, 5.0f)
                    close()
                    moveTo(9.5f, 14.5f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(9.5f)
                    moveTo(11.0f, 13.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(13.0f)
                    lineTo(11.0f, 13.0f)
                    close()
                    moveTo(17.5f, 6.5f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(17.5f)
                    moveTo(19.0f, 5.0f)
                    horizontalLineToRelative(-6.0f)
                    verticalLineToRelative(6.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineTo(5.0f)
                    lineTo(19.0f, 5.0f)
                    close()
                    moveTo(13.0f, 13.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(13.0f)
                    verticalLineTo(13.0f)
                    close()
                    moveTo(14.5f, 14.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(16.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(14.5f)
                    close()
                    moveTo(16.0f, 13.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(13.0f)
                    close()
                    moveTo(13.0f, 16.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(13.0f)
                    verticalLineTo(16.0f)
                    close()
                    moveTo(14.5f, 17.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(19.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(17.5f)
                    close()
                    moveTo(16.0f, 16.0f)
                    horizontalLineToRelative(1.5f)
                    verticalLineToRelative(1.5f)
                    horizontalLineTo(16.0f)
                    verticalLineTo(16.0f)
                    close()
                    moveTo(17.5f, 14.5f)
                    horizontalLineTo(19.0f)
                    verticalLineTo(16.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(14.5f)
                    close()
                    moveTo(17.5f, 17.5f)
                    horizontalLineTo(19.0f)
                    verticalLineTo(19.0f)
                    horizontalLineToRelative(-1.5f)
                    verticalLineTo(17.5f)
                    close()
                    moveTo(22.0f, 7.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineTo(2.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(7.0f)
                    close()
                    moveTo(22.0f, 22.0f)
                    verticalLineToRelative(-5.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(22.0f)
                    close()
                    moveTo(2.0f, 22.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineTo(2.0f)
                    verticalLineTo(22.0f)
                    close()
                    moveTo(2.0f, 2.0f)
                    verticalLineToRelative(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineTo(2.0f)
                    horizontalLineTo(2.0f)
                    close()
                }
            }.also { _qrCodeScanner = it }
        }

    private var _refresh: ImageVector? = null
    val Refresh: ImageVector
        get() {
            _refresh?.let { return it }
            return materialVector(name = "Filled.Refresh") {
                vectorPath {
                    moveTo(17.65f, 6.35f)
                    curveTo(16.2f, 4.9f, 14.21f, 4.0f, 12.0f, 4.0f)
                    curveToRelative(-4.42f, 0.0f, -7.99f, 3.58f, -7.99f, 8.0f)
                    reflectiveCurveToRelative(3.57f, 8.0f, 7.99f, 8.0f)
                    curveToRelative(3.73f, 0.0f, 6.84f, -2.55f, 7.73f, -6.0f)
                    horizontalLineToRelative(-2.08f)
                    curveToRelative(-0.82f, 2.33f, -3.04f, 4.0f, -5.65f, 4.0f)
                    curveToRelative(-3.31f, 0.0f, -6.0f, -2.69f, -6.0f, -6.0f)
                    reflectiveCurveToRelative(2.69f, -6.0f, 6.0f, -6.0f)
                    curveToRelative(1.66f, 0.0f, 3.14f, 0.69f, 4.22f, 1.78f)
                    lineTo(13.0f, 11.0f)
                    horizontalLineToRelative(7.0f)
                    verticalLineTo(4.0f)
                    lineToRelative(-2.35f, 2.35f)
                    close()
                }
            }.also { _refresh = it }
        }

    private var _search: ImageVector? = null
    val Search: ImageVector
        get() {
            _search?.let { return it }
            return materialVector(name = "Filled.Search") {
                vectorPath {
                    moveTo(15.5f, 14.0f)
                    horizontalLineToRelative(-0.79f)
                    lineToRelative(-0.28f, -0.27f)
                    curveTo(15.41f, 12.59f, 16.0f, 11.11f, 16.0f, 9.5f)
                    curveTo(16.0f, 5.91f, 13.09f, 3.0f, 9.5f, 3.0f)
                    reflectiveCurveTo(3.0f, 5.91f, 3.0f, 9.5f)
                    reflectiveCurveTo(5.91f, 16.0f, 9.5f, 16.0f)
                    curveToRelative(1.61f, 0.0f, 3.09f, -0.59f, 4.23f, -1.57f)
                    lineToRelative(0.27f, 0.28f)
                    verticalLineToRelative(0.79f)
                    lineToRelative(5.0f, 4.99f)
                    lineTo(20.49f, 19.0f)
                    lineToRelative(-4.99f, -5.0f)
                    close()
                    moveTo(9.5f, 14.0f)
                    curveTo(7.01f, 14.0f, 5.0f, 11.99f, 5.0f, 9.5f)
                    reflectiveCurveTo(7.01f, 5.0f, 9.5f, 5.0f)
                    reflectiveCurveTo(14.0f, 7.01f, 14.0f, 9.5f)
                    reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
                    close()
                }
            }.also { _search = it }
        }

    private var _selectAll: ImageVector? = null
    val SelectAll: ImageVector
        get() {
            _selectAll?.let { return it }
            return materialVector(name = "Filled.SelectAll") {
                vectorPath {
                    moveTo(3.0f, 5.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(5.0f, 3.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    close()
                    moveTo(3.0f, 13.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(3.0f, 11.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(7.0f, 21.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(7.0f, 19.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(3.0f, 9.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(5.0f, 7.0f)
                    lineTo(3.0f, 7.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(13.0f, 3.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(13.0f, 3.0f)
                    close()
                    moveTo(19.0f, 3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(5.0f, 21.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(3.0f, 19.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(3.0f, 17.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    lineTo(3.0f, 15.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(9.0f, 3.0f)
                    lineTo(7.0f, 3.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(9.0f, 3.0f)
                    close()
                    moveTo(11.0f, 21.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(19.0f, 13.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(19.0f, 21.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(19.0f, 9.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(21.0f, 7.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(19.0f, 17.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(15.0f, 21.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(15.0f, 5.0f)
                    horizontalLineToRelative(2.0f)
                    lineTo(17.0f, 3.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(7.0f, 17.0f)
                    horizontalLineToRelative(10.0f)
                    lineTo(17.0f, 7.0f)
                    lineTo(7.0f, 7.0f)
                    verticalLineToRelative(10.0f)
                    close()
                    moveTo(9.0f, 9.0f)
                    horizontalLineToRelative(6.0f)
                    verticalLineToRelative(6.0f)
                    lineTo(9.0f, 15.0f)
                    lineTo(9.0f, 9.0f)
                    close()
                }
            }.also { _selectAll = it }
        }

    private var _settings: ImageVector? = null
    val Settings: ImageVector
        get() {
            _settings?.let { return it }
            return materialVector(name = "Filled.Settings") {
                vectorPath {
                    moveTo(19.14f, 12.94f)
                    curveToRelative(0.04f, -0.3f, 0.06f, -0.61f, 0.06f, -0.94f)
                    curveToRelative(0.0f, -0.32f, -0.02f, -0.64f, -0.07f, -0.94f)
                    lineToRelative(2.03f, -1.58f)
                    curveToRelative(0.18f, -0.14f, 0.23f, -0.41f, 0.12f, -0.61f)
                    lineToRelative(-1.92f, -3.32f)
                    curveToRelative(-0.12f, -0.22f, -0.37f, -0.29f, -0.59f, -0.22f)
                    lineToRelative(-2.39f, 0.96f)
                    curveToRelative(-0.5f, -0.38f, -1.03f, -0.7f, -1.62f, -0.94f)
                    lineTo(14.4f, 2.81f)
                    curveToRelative(-0.04f, -0.24f, -0.24f, -0.41f, -0.48f, -0.41f)
                    horizontalLineToRelative(-3.84f)
                    curveToRelative(-0.24f, 0.0f, -0.43f, 0.17f, -0.47f, 0.41f)
                    lineTo(9.25f, 5.35f)
                    curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                    lineTo(5.24f, 5.33f)
                    curveToRelative(-0.22f, -0.08f, -0.47f, 0.0f, -0.59f, 0.22f)
                    lineTo(2.74f, 8.87f)
                    curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
                    lineToRelative(2.03f, 1.58f)
                    curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12.0f)
                    reflectiveCurveToRelative(0.02f, 0.64f, 0.07f, 0.94f)
                    lineToRelative(-2.03f, 1.58f)
                    curveToRelative(-0.18f, 0.14f, -0.23f, 0.41f, -0.12f, 0.61f)
                    lineToRelative(1.92f, 3.32f)
                    curveToRelative(0.12f, 0.22f, 0.37f, 0.29f, 0.59f, 0.22f)
                    lineToRelative(2.39f, -0.96f)
                    curveToRelative(0.5f, 0.38f, 1.03f, 0.7f, 1.62f, 0.94f)
                    lineToRelative(0.36f, 2.54f)
                    curveToRelative(0.05f, 0.24f, 0.24f, 0.41f, 0.48f, 0.41f)
                    horizontalLineToRelative(3.84f)
                    curveToRelative(0.24f, 0.0f, 0.44f, -0.17f, 0.47f, -0.41f)
                    lineToRelative(0.36f, -2.54f)
                    curveToRelative(0.59f, -0.24f, 1.13f, -0.56f, 1.62f, -0.94f)
                    lineToRelative(2.39f, 0.96f)
                    curveToRelative(0.22f, 0.08f, 0.47f, 0.0f, 0.59f, -0.22f)
                    lineToRelative(1.92f, -3.32f)
                    curveToRelative(0.12f, -0.22f, 0.07f, -0.47f, -0.12f, -0.61f)
                    lineTo(19.14f, 12.94f)
                    close()
                    moveTo(12.0f, 15.6f)
                    curveToRelative(-1.98f, 0.0f, -3.6f, -1.62f, -3.6f, -3.6f)
                    reflectiveCurveToRelative(1.62f, -3.6f, 3.6f, -3.6f)
                    reflectiveCurveToRelative(3.6f, 1.62f, 3.6f, 3.6f)
                    reflectiveCurveTo(13.98f, 15.6f, 12.0f, 15.6f)
                    close()
                }
            }.also { _settings = it }
        }

    private var _textFields: ImageVector? = null
    val TextFields: ImageVector
        get() {
            _textFields?.let { return it }
            return materialVector(name = "Filled.TextFields") {
                vectorPath {
                    moveTo(2.5f, 4.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineToRelative(12.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineTo(7.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(4.0f)
                    horizontalLineTo(2.5f)
                    close()
                    moveTo(21.5f, 9.0f)
                    horizontalLineToRelative(-9.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(7.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(-7.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineTo(9.0f)
                    close()
                }
            }.also { _textFields = it }
        }

    private var _translate: ImageVector? = null
    val Translate: ImageVector
        get() {
            _translate?.let { return it }
            return materialVector(name = "Filled.Translate") {
                vectorPath {
                    moveTo(12.87f, 15.07f)
                    lineToRelative(-2.54f, -2.51f)
                    lineToRelative(0.03f, -0.03f)
                    curveToRelative(1.74f, -1.94f, 2.98f, -4.17f, 3.71f, -6.53f)
                    lineTo(17.0f, 6.0f)
                    lineTo(17.0f, 4.0f)
                    horizontalLineToRelative(-7.0f)
                    lineTo(10.0f, 2.0f)
                    lineTo(8.0f, 2.0f)
                    verticalLineToRelative(2.0f)
                    lineTo(1.0f, 4.0f)
                    verticalLineToRelative(1.99f)
                    horizontalLineToRelative(11.17f)
                    curveTo(11.5f, 7.92f, 10.44f, 9.75f, 9.0f, 11.35f)
                    curveTo(8.07f, 10.32f, 7.3f, 9.19f, 6.69f, 8.0f)
                    horizontalLineToRelative(-2.0f)
                    curveToRelative(0.73f, 1.63f, 1.73f, 3.17f, 2.98f, 4.56f)
                    lineToRelative(-5.09f, 5.02f)
                    lineTo(4.0f, 19.0f)
                    lineToRelative(5.0f, -5.0f)
                    lineToRelative(3.11f, 3.11f)
                    lineToRelative(0.76f, -2.04f)
                    close()
                    moveTo(18.5f, 10.0f)
                    horizontalLineToRelative(-2.0f)
                    lineTo(12.0f, 22.0f)
                    horizontalLineToRelative(2.0f)
                    lineToRelative(1.12f, -3.0f)
                    horizontalLineToRelative(4.75f)
                    lineTo(21.0f, 22.0f)
                    horizontalLineToRelative(2.0f)
                    lineToRelative(-4.5f, -12.0f)
                    close()
                    moveTo(15.88f, 17.0f)
                    lineToRelative(1.62f, -4.33f)
                    lineTo(19.12f, 17.0f)
                    horizontalLineToRelative(-3.24f)
                    close()
                }
            }.also { _translate = it }
        }

    private var _bolt: ImageVector? = null
    val Bolt: ImageVector
        get() {
            _bolt?.let { return it }
            return materialVector(name = "Filled.Bolt") {
                vectorPath {
                    moveTo(11.0f, 21.0f)
                    horizontalLineToRelative(-1.0f)
                    lineToRelative(1.0f, -7.0f)
                    horizontalLineTo(7.5f)
                    curveToRelative(-0.58f, 0.0f, -0.57f, -0.32f, -0.38f, -0.66f)
                    curveToRelative(0.19f, -0.34f, 0.05f, -0.08f, 0.07f, -0.12f)
                    curveTo(8.48f, 10.94f, 10.42f, 7.54f, 13.0f, 3.0f)
                    horizontalLineToRelative(1.0f)
                    lineToRelative(-1.0f, 7.0f)
                    horizontalLineToRelative(3.5f)
                    curveToRelative(0.49f, 0.0f, 0.56f, 0.33f, 0.47f, 0.51f)
                    lineToRelative(-0.07f, 0.15f)
                    curveTo(12.96f, 17.55f, 11.0f, 21.0f, 11.0f, 21.0f)
                    close()
                }
            }.also { _bolt = it }
        }

    private var _autoAwesome: ImageVector? = null
    val AutoAwesome: ImageVector
        get() {
            _autoAwesome?.let { return it }
            return materialVector(name = "Filled.AutoAwesome") {
                vectorPath {
                    moveTo(19.0f, 9.0f)
                    lineToRelative(1.25f, -2.75f)
                    lineTo(23.0f, 5.0f)
                    lineToRelative(-2.75f, -1.25f)
                    lineTo(19.0f, 1.0f)
                    lineToRelative(-1.25f, 2.75f)
                    lineTo(15.0f, 5.0f)
                    lineToRelative(2.75f, 1.25f)
                    lineTo(19.0f, 9.0f)
                    close()
                    moveTo(11.5f, 9.5f)
                    lineTo(9.0f, 4.0f)
                    lineTo(6.5f, 9.5f)
                    lineTo(1.0f, 12.0f)
                    lineToRelative(5.5f, 2.5f)
                    lineTo(9.0f, 20.0f)
                    lineToRelative(2.5f, -5.5f)
                    lineTo(17.0f, 12.0f)
                    lineToRelative(-5.5f, -2.5f)
                    close()
                    moveTo(19.0f, 15.0f)
                    lineToRelative(-1.25f, 2.75f)
                    lineTo(15.0f, 19.0f)
                    lineToRelative(2.75f, 1.25f)
                    lineTo(19.0f, 23.0f)
                    lineToRelative(1.25f, -2.75f)
                    lineTo(23.0f, 19.0f)
                    lineToRelative(-2.75f, -1.25f)
                    lineTo(19.0f, 15.0f)
                    close()
                }
            }.also { _autoAwesome = it }
        }
}
