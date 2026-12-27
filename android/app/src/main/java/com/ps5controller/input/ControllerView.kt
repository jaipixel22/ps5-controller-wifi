package com.ps5controller.input

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.ps5controller.net.InputMessage
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.cos
import kotlin.math.sin

class ControllerView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onInputEvent: ((InputMessage) -> Unit)? = null

    // Colores
    private val colorBg = Color.parseColor("#000000")
    private val colorTrigger = Color.parseColor("#2A2A2A")
    private val colorTriggerPressed = Color.parseColor("#4A4A6A")
    private val colorABXY_Y = Color.parseColor("#FFD700") // amarillo
    private val colorABXY_B = Color.parseColor("#FF3333") // rojo
    private val colorABXY_A = Color.parseColor("#33CC33") // verde
    private val colorABXY_X = Color.parseColor("#3399FF") // azul
    private val colorABXYText = Color.parseColor("#111111")
    private val colorABXYBorder = Color.parseColor("#555555")
    private val colorStickRing = Color.parseColor("#FFFFFF")
    private val colorStickCore = Color.parseColor("#666666")
    private val colorStickCoreActive = Color.parseColor("#00D4FF")
    private val colorSystem = Color.parseColor("#333333")
    private val colorSystemPressed = Color.parseColor("#555555")
    private val colorDpadBlock = Color.parseColor("#1A1A1A")
    private val colorDpadBorder = Color.parseColor("#666666")
    private val colorDpadArrow = Color.parseColor("#AAAAAA")
    private val colorLabel = Color.parseColor("#888888")
    private val colorLabelActive = Color.parseColor("#FFFFFF")

    // Paints pre-creados
    private val paintBg = Paint().apply { color = colorBg; style = Paint.Style.FILL }
    private val paintTrigger = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorTrigger; style = Paint.Style.FILL }
    private val paintTriggerPressed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorTriggerPressed; style = Paint.Style.FILL }
    private val paintStickRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickRing; style = Paint.Style.STROKE; strokeWidth = 5f }
    private val paintStickCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickCore; style = Paint.Style.FILL }
    private val paintStickCoreActive = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickCoreActive; style = Paint.Style.FILL }
    private val paintSystem = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSystem; style = Paint.Style.FILL }
    private val paintSystemPressed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSystemPressed; style = Paint.Style.FILL }
    private val paintDpadBlock = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpadBlock; style = Paint.Style.FILL }
    private val paintDpadBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpadBorder; style = Paint.Style.STROKE; strokeWidth = 2f }
    private val paintLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorLabel; textAlign = Paint.Align.CENTER; textSize = 16f; isFakeBoldText = true
    }
    private val paintLabelActive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorLabelActive; textAlign = Paint.Align.CENTER; textSize = 16f; isFakeBoldText = true
    }
    private val paintABXYText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorABXYText; textAlign = Paint.Align.CENTER; textSize = 20f; isFakeBoldText = true
    }
    private val paintABXYBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorABXYBorder; style = Paint.Style.STROKE; strokeWidth = 2f
    }
    private val paintDpadArrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpadArrow; style = Paint.Style.FILL }

    // Estado
    private val pressedButtons = mutableSetOf<String>()
    private var leftStickX = 0f; private var leftStickY = 0f
    private var rightStickX = 0f; private var rightStickY = 0f
    private var leftStickActive = false; private var rightStickActive = false
    private var leftStickPointerId = -1; private var rightStickPointerId = -1

    // Mapeo pointer -> acción
    private val pointerActions = mutableMapOf<Int, String>()

    // Geometría
    private var w = 0f; private var h = 0f

    // Gatillos (esquinas izquierdas, rotados 90°: arriba=RT/RB, abajo=LT/LB)
    private var rtRect = RectF(); private var rbRect = RectF()
    private var ltRect = RectF(); private var lbRect = RectF()

    // ABXY (centro-izquierda en rombo)
    private var yCx = 0f; private var yCy = 0f  // izquierda, amarillo
    private var bCx = 0f; private var bCy = 0f  // arriba, rojo
    private var aCx = 0f; private var aCy = 0f  // derecha, verde
    private var xCx = 0f; private var xCy = 0f  // abajo, azul
    private var abxyR = 0f

    // Sticks (R arriba-derecha, L centro-abajo)
    private var rightStickCx = 0f; private var rightStickCy = 0f; private var rightStickR = 0f
    private var leftStickCx = 0f; private var leftStickCy = 0f; private var leftStickR = 0f

    // Sistema (borde derecho): START arriba, SELECT abajo
    private var startRect = RectF(); private var selectRect = RectF()

    // D-pad (esquina inferior derecha)
    private var dpadCx = 0f; private var dpadCy = 0f; private var dpadSize = 0f

    // Touchpad (centro)
    private var touchpadRect = RectF()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        this.w = w.toFloat(); this.h = h.toFloat()
        computeLayout()
    }

    private fun computeLayout() {
        val cx = w / 2f
        val cy = h / 2f
        val unit = minOf(w, h) * 0.055f

        // === GATILLOS (esquinas izquierdas, rotados 90° antihorario) ===
        // En rotación 90° antihorario: la parte "superior" del mando queda a la izquierda
        // RT/RB arriba-izquierda, LT/LB abajo-izquierda
        val trigW = w * 0.18f
        val trigH = h * 0.22f
        val trigGap = h * 0.06f

        // RT - esquina superior izquierda
        rtRect = RectF(w * 0.02f, h * 0.04f, w * 0.02f + trigW, h * 0.04f + trigH)
        // RB - debajo de RT
        rbRect = RectF(rtRect.left, rtRect.bottom + trigGap, rtRect.right, rtRect.bottom + trigGap + trigH)
        // LT - esquina inferior izquierda
        ltRect = RectF(w * 0.02f, h - h * 0.04f - trigH, w * 0.02f + trigW, h - h * 0.04f)
        // LB - encima de LT
        lbRect = RectF(ltRect.left, ltRect.top - trigGap - trigH, ltRect.right, ltRect.top - trigGap)

        // === ABXY (centro-izquierda en rombo) ===
        abxyR = unit * 2.2f
        val abxyCx = w * 0.28f
        val abxyCy = cy
        val abxySpread = unit * 3.0f

        yCx = abxyCx - abxySpread; yCy = abxyCy         // izquierda - amarillo
        bCx = abxyCx; bCy = abxyCy - abxySpread          // arriba - rojo
        aCx = abxyCx + abxySpread; aCy = abxyCy          // derecha - verde
        xCx = abxyCx; xCy = abxyCy + abxySpread          // abajo - azul

        // === STICKS (R arriba-derecha, L centro-abajo) ===
        // Right stick - zona superior derecha
        rightStickR = unit * 3.5f
        rightStickCx = w * 0.75f
        rightStickCy = h * 0.30f

        // Left stick - centro-abajo
        leftStickR = unit * 3.5f
        leftStickCx = w * 0.50f
        leftStickCy = h * 0.72f

        // === SISTEMA (borde derecho): START arriba, SELECT abajo ===
        val sysW = w * 0.10f
        val sysH = h * 0.10f
        val sysX = w - w * 0.04f - sysW
        val sysGap = h * 0.04f

        startRect = RectF(sysX, h * 0.35f, sysX + sysW, h * 0.35f + sysH)
        selectRect = RectF(sysX, startRect.bottom + sysGap, sysX + sysW, startRect.bottom + sysGap + sysH)

        // === D-PAD (esquina inferior derecha) ===
        dpadSize = unit * 4.0f
        dpadCx = w * 0.82f
        dpadCy = h * 0.78f

        // === TOUCHPAD (centro) ===
        val tpW = w * 0.14f
        val tpH = h * 0.10f
        touchpadRect = RectF(cx - tpW / 2f, cy - tpH / 2f, cx + tpW / 2f, cy + tpH / 2f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, w, h, paintBg)

        drawTriggers(canvas)
        drawABXY(canvas)
        drawSticks(canvas)
        drawSystem(canvas)
        drawDpad(canvas)
        drawTouchpad(canvas)
    }

    // --- GATILLOS ---
    private fun drawTriggers(canvas: Canvas) {
        drawRect(canvas, rtRect, "RT", "rt" in pressedButtons)
        drawRect(canvas, rbRect, "RB", "rb" in pressedButtons)
        drawRect(canvas, ltRect, "LT", "lt" in pressedButtons)
        drawRect(canvas, lbRect, "LB", "lb" in pressedButtons)
    }

    private fun drawRect(canvas: Canvas, rect: RectF, label: String, pressed: Boolean) {
        canvas.drawRoundRect(rect, 14f, 14f, if (pressed) paintTriggerPressed else paintTrigger)
        val p = if (pressed) paintLabelActive else paintLabel
        canvas.drawText(label, rect.centerX(), rect.centerY() + p.textSize / 3f, p)
    }

    // --- ABXY ---
    private fun drawABXY(canvas: Canvas) {
        drawABXYBtn(canvas, yCx, yCy, colorABXY_Y, "Y", "y" in pressedButtons)
        drawABXYBtn(canvas, bCx, bCy, colorABXY_B, "B", "b" in pressedButtons)
        drawABXYBtn(canvas, aCx, aCy, colorABXY_A, "A", "a" in pressedButtons)
        drawABXYBtn(canvas, xCx, xCy, colorABXY_X, "X", "x" in pressedButtons)
    }

    private fun drawABXYBtn(canvas: Canvas, cx: Float, cy: Float, color: Int, label: String, pressed: Boolean) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (pressed) brighten(color, 60) else color
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, abxyR, fill)
        canvas.drawCircle(cx, cy, abxyR, paintABXYBorder)
        val p = if (pressed) paintLabelActive else paintABXYText
        canvas.drawText(label, cx, cy + p.textSize / 3f, p)
    }

    private fun brighten(color: Int, amount: Int): Int {
        val r = minOf(255, Color.red(color) + amount)
        val g = minOf(255, Color.green(color) + amount)
        val b = minOf(255, Color.blue(color) + amount)
        return Color.rgb(r, g, b)
    }

    // --- STICKS ---
    private fun drawSticks(canvas: Canvas) {
        drawStick(canvas, rightStickCx, rightStickCy, rightStickR, rightStickX, rightStickY, rightStickActive, "R")
        drawStick(canvas, leftStickCx, leftStickCy, leftStickR, leftStickX, leftStickY, leftStickActive, "L")
    }

    private fun drawStick(canvas: Canvas, cx: Float, cy: Float, r: Float, sx: Float, sy: Float, active: Boolean, label: String) {
        // Anillo exterior blanco grueso
        canvas.drawCircle(cx, cy, r, paintStickRing)
        // Núcleo
        val innerR = r * 0.40f
        val nx = cx + sx * r * 0.5f
        val ny = cy + sy * r * 0.5f
        canvas.drawCircle(nx, ny, innerR, if (active) paintStickCoreActive else paintStickCore)
        // Etiqueta
        val p = if (active) paintLabelActive else paintLabel
        canvas.drawText(label, cx, cy - r - 8f, p)
    }

    // --- SISTEMA ---
    private fun drawSystem(canvas: Canvas) {
        drawRect(canvas, startRect, "START", "start" in pressedButtons)
        drawRect(canvas, selectRect, "SELECT", "select" in pressedButtons)
    }

    // --- D-PAD ---
    private fun drawDpad(canvas: Canvas) {
        val half = dpadSize / 2f
        val blockW = dpadSize * 0.38f
        val blockH = dpadSize * 0.38f
        val gap = dpadSize * 0.06f

        // Bloque UP
        val upRect = RectF(dpadCx - blockW / 2f, dpadCy - half, dpadCx + blockW / 2f, dpadCy - half + blockH)
        // Bloque DOWN
        val downRect = RectF(dpadCx - blockW / 2f, dpadCy + half - blockH, dpadCx + blockW / 2f, dpadCy + half)
        // Bloque LEFT
        val leftRect = RectF(dpadCx - half, dpadCy - blockH / 2f, dpadCx - half + blockW, dpadCy + blockH / 2f)
        // Bloque RIGHT
        val rightRect = RectF(dpadCx + half - blockW, dpadCy - blockH / 2f, dpadCx + half, dpadCy + blockH / 2f)

        drawDpadBlock(canvas, upRect, "dpad_up", 0f)
        drawDpadBlock(canvas, downRect, "dpad_down", 180f)
        drawDpadBlock(canvas, leftRect, "dpad_left", 270f)
        drawDpadBlock(canvas, rightRect, "dpad_right", 90f)
    }

    private fun drawDpadBlock(canvas: Canvas, rect: RectF, key: String, arrowDeg: Float) {
        val pressed = key in pressedButtons
        canvas.drawRoundRect(rect, 6f, 6f, if (pressed) paintTriggerPressed else paintDpadBlock)
        canvas.drawRoundRect(rect, 6f, 6f, paintDpadBorder)

        // Flecha apuntando al centro
        canvas.save()
        val cx = rect.centerX()
        val cy = rect.centerY()
        canvas.rotate(arrowDeg, cx, cy)
        val path = Path()
        val s = rect.width() * 0.25f
        path.moveTo(cx, cy - s)
        path.lineTo(cx - s * 0.6f, cy + s * 0.4f)
        path.lineTo(cx + s * 0.6f, cy + s * 0.4f)
        path.close()
        canvas.drawPath(path, paintDpadArrow)
        canvas.restore()
    }

    // --- TOUCHPAD ---
    private fun drawTouchpad(canvas: Canvas) {
        val paintTp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111111"); style = Paint.Style.FILL }
        canvas.drawRoundRect(touchpadRect, 12f, 12f, paintTp)
        canvas.drawRoundRect(touchpadRect, 12f, 12f, paintDpadBorder)
        val p = if ("touchpad" in pressedButtons) paintLabelActive else paintLabel
        canvas.drawText("TP", touchpadRect.centerX(), touchpadRect.centerY() + 5f, p)
    }

    // ==================== TOUCH ====================
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> handleTouch(event, true, 0)
            MotionEvent.ACTION_POINTER_DOWN -> handleTouch(event, true, event.actionIndex)
            MotionEvent.ACTION_MOVE -> handleMove(event)
            MotionEvent.ACTION_UP -> handleTouch(event, false, event.actionIndex)
            MotionEvent.ACTION_POINTER_UP -> handleTouch(event, false, event.actionIndex)
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    private fun handleTouch(event: MotionEvent, isDown: Boolean, index: Int) {
        val x = event.getX(index)
        val y = event.getY(index)
        val id = event.getPointerId(index)

        if (!isDown) {
            val action = pointerActions[id]
            if (action != null) releaseAction(action, id)
            return
        }

        // === STICKS (prioridad alta) ===
        val rDist = hypot(x - rightStickCx, y - rightStickCy)
        val lDist = hypot(x - leftStickCx, y - leftStickCy)

        if (rDist < rightStickR * 1.15f && rDist <= lDist) {
            rightStickActive = true
            rightStickPointerId = id
            pointerActions[id] = "stick_right"
            updateRightStick(x, y)
            return
        }
        if (lDist < leftStickR * 1.15f && lDist < rDist) {
            leftStickActive = true
            leftStickPointerId = id
            pointerActions[id] = "stick_left"
            updateLeftStick(x, y)
            return
        }

        // === GATILLOS ===
        if (rtRect.contains(x, y)) { pressButton("rt", id); return }
        if (rbRect.contains(x, y)) { pressButton("rb", id); return }
        if (ltRect.contains(x, y)) { pressButton("lt", id); return }
        if (lbRect.contains(x, y)) { pressButton("lb", id); return }

        // === ABXY ===
        if (checkCircle(x, y, yCx, yCy, abxyR)) { pressButton("y", id); return }
        if (checkCircle(x, y, bCx, bCy, abxyR)) { pressButton("b", id); return }
        if (checkCircle(x, y, aCx, aCy, abxyR)) { pressButton("a", id); return }
        if (checkCircle(x, y, xCx, xCy, abxyR)) { pressButton("x", id); return }

        // === SISTEMA ===
        if (startRect.contains(x, y)) { pressButton("start", id); return }
        if (selectRect.contains(x, y)) { pressButton("select", id); return }

        // === D-PAD ===
        if (checkDpad(x, y)) { pressDpad(x, y, id); return }

        // === TOUCHPAD ===
        if (touchpadRect.contains(x, y)) { pressButton("touchpad", id); return }
    }

    private fun handleMove(event: MotionEvent) {
        for (i in 0 until event.pointerCount) {
            val id = event.getPointerId(i)
            val x = event.getX(i)
            val y = event.getY(i)
            if (id == rightStickPointerId && rightStickActive) updateRightStick(x, y)
            else if (id == leftStickPointerId && leftStickActive) updateLeftStick(x, y)
        }
    }

    private fun updateRightStick(x: Float, y: Float) {
        // Compensar rotación 90° antihorario: ejes se invierten
        val dx = x - rightStickCx
        val dy = y - rightStickCy
        val dist = hypot(dx, dy)
        val maxDist = rightStickR

        // Rotar 90° antihorario: (dx, dy) -> (dy, -dx)
        val rx = dy
        val ry = -dx

        if (dist > maxDist) {
            rightStickX = rx / dist
            rightStickY = ry / dist
        } else {
            rightStickX = rx / maxDist
            rightStickY = ry / maxDist
        }
        onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", (rightStickX * 32767).toInt(), (rightStickY * 32767).toInt()))
        invalidate()
    }

    private fun updateLeftStick(x: Float, y: Float) {
        val dx = x - leftStickCx
        val dy = y - leftStickCy
        val dist = hypot(dx, dy)
        val maxDist = leftStickR

        // Rotar 90° antihorario: (dx, dy) -> (dy, -dx)
        val lx = dy
        val ly = -dx

        if (dist > maxDist) {
            leftStickX = lx / dist
            leftStickY = ly / dist
        } else {
            leftStickX = lx / maxDist
            leftStickY = ly / maxDist
        }
        onInputEvent?.invoke(InputMessage.StickEvent("stick", "left", (leftStickX * 32767).toInt(), (leftStickY * 32767).toInt()))
        invalidate()
    }

    private fun pressButton(name: String, pointerId: Int) {
        pointerActions[pointerId] = name
        toggleButton(name, true)
    }

    private fun pressDpad(x: Float, y: Float, pointerId: Int) {
        val dx = x - dpadCx
        val dy = y - dpadCy
        val absDx = abs(dx)
        val absDy = abs(dy)

        // Compensar rotación 90° antihorario para el D-pad
        val dir: String? = when {
            absDy > absDx && absDy > dpadSize * 0.10f -> if (dy < 0) "dpad_right" else "dpad_left"
            absDx > absDy && absDx > dpadSize * 0.10f -> if (dx < 0) "dpad_down" else "dpad_up"
            else -> null
        }
        dir?.let {
            pointerActions[pointerId] = it
            toggleButton(it, true)
        }
    }

    private fun releaseAction(action: String, pointerId: Int) {
        pointerActions.remove(pointerId)
        when (action) {
            "stick_left" -> {
                leftStickActive = false
                leftStickPointerId = -1
                leftStickX = 0f; leftStickY = 0f
                onInputEvent?.invoke(InputMessage.StickEvent("stick", "left", 0, 0))
            }
            "stick_right" -> {
                rightStickActive = false
                rightStickPointerId = -1
                rightStickX = 0f; rightStickY = 0f
                onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", 0, 0))
            }
            else -> toggleButton(action, false)
        }
        invalidate()
    }

    private fun releaseAll() {
        pointerActions.clear()
        for (btn in pressedButtons.toList()) {
            onInputEvent?.invoke(InputMessage.ButtonEvent("button", btn, false))
        }
        pressedButtons.clear()
        leftStickActive = false; rightStickActive = false
        leftStickPointerId = -1; rightStickPointerId = -1
        leftStickX = 0f; leftStickY = 0f
        rightStickX = 0f; rightStickY = 0f
        invalidate()
    }

    private fun toggleButton(name: String, pressed: Boolean) {
        if (pressed) pressedButtons.add(name) else pressedButtons.remove(name)
        onInputEvent?.invoke(InputMessage.ButtonEvent("button", name, pressed))
        invalidate()
    }

    private fun checkCircle(px: Float, py: Float, cx: Float, cy: Float, r: Float) = hypot(px - cx, py - cy) <= r

    private fun checkDpad(x: Float, y: Float): Boolean {
        val half = dpadSize / 2f
        return x >= dpadCx - half && x <= dpadCx + half && y >= dpadCy - half && y <= dpadCy + half
    }
}