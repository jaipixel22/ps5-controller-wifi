package com.ps5controller.input

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.ps5controller.net.InputMessage
import kotlin.math.abs
import kotlin.math.hypot

class ControllerView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onInputEvent: ((InputMessage) -> Unit)? = null

    // Colores
    private val colorBg = Color.parseColor("#000000")
    private val colorTrigger = Color.parseColor("#9E9E9E")
    private val colorTriggerPressed = Color.parseColor("#5C5C5C")
    private val colorTriggerText = Color.parseColor("#111111")
    private val colorABXY_Y = Color.parseColor("#FFD700")
    private val colorABXY_B = Color.parseColor("#FF3333")
    private val colorABXY_A = Color.parseColor("#33CC33")
    private val colorABXY_X = Color.parseColor("#3399FF")
    private val colorABXYText = Color.parseColor("#111111")
    private val colorABXYBorder = Color.parseColor("#444444")
    private val colorStickRing = Color.parseColor("#FFFFFF")
    private val colorStickCore = Color.parseColor("#8A8A8A")
    private val colorStickCoreActive = Color.parseColor("#00D4FF")
    private val colorStickLabel = Color.parseColor("#111111")
    private val colorSystem = Color.parseColor("#9E9E9E")
    private val colorSystemPressed = Color.parseColor("#5C5C5C")
    private val colorSystemText = Color.parseColor("#111111")
    private val colorDpadBlock = Color.parseColor("#1A1A1A")
    private val colorDpadBorder = Color.parseColor("#666666")
    private val colorDpadArrow = Color.parseColor("#AAAAAA")
    private val colorDpadPressed = Color.parseColor("#333355")

    // Paints pre-creados
    private val paintBg = Paint().apply { color = colorBg; style = Paint.Style.FILL }
    private val paintTrigger = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorTrigger; style = Paint.Style.FILL }
    private val paintTriggerPressed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorTriggerPressed; style = Paint.Style.FILL }
    private val paintStickRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickRing; style = Paint.Style.STROKE; strokeWidth = 6f }
    private val paintStickCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickCore; style = Paint.Style.FILL }
    private val paintStickCoreActive = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickCoreActive; style = Paint.Style.FILL }
    private val paintSystem = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSystem; style = Paint.Style.FILL }
    private val paintSystemPressed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorSystemPressed; style = Paint.Style.FILL }
    private val paintDpadBlock = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpadBlock; style = Paint.Style.FILL }
    private val paintDpadBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpadBorder; style = Paint.Style.STROKE; strokeWidth = 2f }
    private val paintDpadArrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpadArrow; style = Paint.Style.FILL }
    private val paintDpadPressed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpadPressed; style = Paint.Style.FILL }
    private val paintABXYBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorABXYBorder; style = Paint.Style.STROKE; strokeWidth = 3f
    }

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

    // Gatillos y hombros (esquinas superiores)
    private var ltRect = RectF(); private var lbRect = RectF()
    private var rbRect = RectF(); private var rtRect = RectF()

    // ABXY (rombo zona derecha-alta)
    private var yCx = 0f; private var yCy = 0f
    private var bCx = 0f; private var bCy = 0f
    private var aCx = 0f; private var aCy = 0f
    private var xCx = 0f; private var xCy = 0f
    private var abxyR = 0f

    // Sticks (L mitad inferior izquierda, R zona inferior derecha)
    private var leftStickCx = 0f; private var leftStickCy = 0f; private var leftStickR = 0f
    private var rightStickCx = 0f; private var rightStickCy = 0f; private var rightStickR = 0f

    // Sistema (centro superior, cápsulas lado a lado)
    private var startRect = RectF(); private var selectRect = RectF()

    // D-pad (a la derecha del stick L)
    private var dpadCx = 0f; private var dpadCy = 0f; private var dpadSize = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        this.w = w.toFloat(); this.h = h.toFloat()
        computeLayout()
    }

    private fun computeLayout() {
        val m = minOf(w, h)

        // === GATILLOS Y HOMBROS - esquinas superiores ===
        val trigW = w * 0.11f
        val trigH = h * 0.13f
        val trigTop = h * 0.03f
        val trigGap = w * 0.015f
        val edgeX = w * 0.02f

        // Izquierda: LT y LB lado a lado
        ltRect = RectF(edgeX, trigTop, edgeX + trigW, trigTop + trigH)
        lbRect = RectF(ltRect.right + trigGap, trigTop, lbRect.right.takeIf { false } ?: (ltRect.right + trigGap + trigW), trigTop + trigH)

        // Derecha: RB y RT lado a lado
        rtRect = RectF(w - edgeX - trigW, trigTop, w - edgeX, trigTop + trigH)
        rbRect = RectF(rtRect.left - trigGap - trigW, trigTop, rtRect.left - trigGap, trigTop + trigH)

        // === ABXY - rombo Xbox (Y arriba, B derecha, A abajo, X izquierda) escalado 1.6x ===
        abxyR = m * 0.083f  // 0.052 * 1.6
        val abxyCx = w * 0.78f
        val abxyCy = h * 0.45f
        val abxySpread = m * 0.125f  // 0.078 * 1.6

        // Formato Xbox: Y arriba, B derecha, A abajo, X izquierda
        yCx = abxyCx; yCy = abxyCy - abxySpread  // arriba - amarillo
        bCx = abxyCx + abxySpread; bCy = abxyCy   // derecha - rojo
        aCx = abxyCx; aCy = abxyCy + abxySpread   // abajo - verde
        xCx = abxyCx - abxySpread; xCy = abxyCy   // izquierda - azul

        // === STICK L - mitad inferior izquierda (escalado 1.5x) ===
        leftStickR = m * 0.15f  // 0.10 * 1.5
        leftStickCx = w * 0.20f
        leftStickCy = h * 0.72f

        // === D-PAD - a la derecha del stick L (escalado 1.6x) ===
        dpadSize = m * 0.339f  // 0.212 * 1.6
        dpadCx = w * 0.44f
        dpadCy = h * 0.72f

        // === STICK R - zona inferior derecha (escalado 1.5x) ===
        rightStickR = m * 0.15f  // 0.10 * 1.5
        rightStickCx = w * 0.78f
        rightStickCy = h * 0.74f

        // === START / SELECT - centro superior, lado a lado (escalado 1.3x) ===
        val capW = m * 0.169f  // 0.13 * 1.3
        val capH = m * 0.072f  // 0.055 * 1.3
        val capGap = m * 0.033f  // 0.025 * 1.3
        val capY = h * 0.20f
        val capCx = w / 2f

        startRect = RectF(capCx + capGap / 2f, capY, capCx + capGap / 2f + capW, capY + capH)
        selectRect = RectF(capCx - capGap / 2f - capW, capY, capCx - capGap / 2f, capY + capH)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, w, h, paintBg)

        drawTriggers(canvas)
        drawSystem(canvas)
        drawABXY(canvas)
        drawSticks(canvas)
        drawDpad(canvas)
    }

    // --- GATILLOS Y HOMBROS ---
    private fun drawTriggers(canvas: Canvas) {
        drawTrigger(canvas, ltRect, "LT", "lt" in pressedButtons)
        drawTrigger(canvas, lbRect, "LB", "lb" in pressedButtons)
        drawTrigger(canvas, rbRect, "RB", "rb" in pressedButtons)
        drawTrigger(canvas, rtRect, "RT", "rt" in pressedButtons)
    }

    private fun drawTrigger(canvas: Canvas, rect: RectF, label: String, pressed: Boolean) {
        canvas.drawRoundRect(rect, 14f, 14f, if (pressed) paintTriggerPressed else paintTrigger)
        // Texto derecho, centrado, sin rotación
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTriggerText
            textAlign = Paint.Align.CENTER
            textSize = minOf(rect.width(), rect.height()) * 0.38f
            isFakeBoldText = true
        }
        canvas.drawText(label, rect.centerX(), rect.centerY() + p.textSize / 3f, p)
    }

    // --- SISTEMA (centro superior, lado a lado) ---
    private fun drawSystem(canvas: Canvas) {
        drawCapsule(canvas, selectRect, "SELECT", "select" in pressedButtons)
        drawCapsule(canvas, startRect, "START", "start" in pressedButtons)
    }

    private fun drawCapsule(canvas: Canvas, rect: RectF, label: String, pressed: Boolean) {
        val radius = rect.height() / 2f
        canvas.drawRoundRect(rect, radius, radius, if (pressed) paintSystemPressed else paintSystem)
        // Texto derecho, centrado, sin rotación
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSystemText
            textAlign = Paint.Align.CENTER
            textSize = minOf(rect.height() * 0.55f, rect.width() / (label.length * 0.65f))
            isFakeBoldText = true
        }
        canvas.drawText(label, rect.centerX(), rect.centerY() + p.textSize / 3f, p)
    }

    // --- ABXY (formato Xbox: Y arriba, B derecha, A abajo, X izquierda) ---
    private fun drawABXY(canvas: Canvas) {
        drawABXYBtn(canvas, yCx, yCy, colorABXY_Y, "Y", "y" in pressedButtons)  // arriba
        drawABXYBtn(canvas, bCx, bCy, colorABXY_B, "B", "b" in pressedButtons)  // derecha
        drawABXYBtn(canvas, aCx, aCy, colorABXY_A, "A", "a" in pressedButtons)  // abajo
        drawABXYBtn(canvas, xCx, xCy, colorABXY_X, "X", "x" in pressedButtons)  // izquierda
    }

    private fun drawABXYBtn(canvas: Canvas, cx: Float, cy: Float, btnColor: Int, label: String, pressed: Boolean) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (pressed) brighten(btnColor, 70) else btnColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, abxyR, fill)
        canvas.drawCircle(cx, cy, abxyR, paintABXYBorder)
        // Letra negra grande, derecha, sin rotación
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorABXYText
            textAlign = Paint.Align.CENTER
            textSize = abxyR * 0.95f
            isFakeBoldText = true
        }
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
        drawStick(canvas, leftStickCx, leftStickCy, leftStickR, leftStickX, leftStickY, leftStickActive, "L")
        drawStick(canvas, rightStickCx, rightStickCy, rightStickR, rightStickX, rightStickY, rightStickActive, "R")
    }

    private fun drawStick(canvas: Canvas, cx: Float, cy: Float, r: Float, sx: Float, sy: Float, active: Boolean, label: String) {
        // Anillo exterior blanco grueso
        canvas.drawCircle(cx, cy, r, paintStickRing)
        // Núcleo desplazado
        val innerR = r * 0.42f
        val nx = cx + sx * r * 0.5f
        val ny = cy + sy * r * 0.5f
        canvas.drawCircle(nx, ny, innerR, if (active) paintStickCoreActive else paintStickCore)
        // Letra negra centrada dentro del núcleo, sin rotación
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorStickLabel
            textAlign = Paint.Align.CENTER
            textSize = innerR * 0.9f
            isFakeBoldText = true
        }
        canvas.drawText(label, nx, ny + p.textSize / 3f, p)
    }

    // --- D-PAD ---
    private fun drawDpad(canvas: Canvas) {
        val half = dpadSize / 2f
        val blockW = dpadSize * 0.38f
        val blockH = dpadSize * 0.38f

        val upRect = RectF(dpadCx - blockW / 2f, dpadCy - half, dpadCx + blockW / 2f, dpadCy - half + blockH)
        val downRect = RectF(dpadCx - blockW / 2f, dpadCy + half - blockH, dpadCx + blockW / 2f, dpadCy + half)
        val leftRect = RectF(dpadCx - half, dpadCy - blockH / 2f, dpadCx - half + blockW, dpadCy + blockH / 2f)
        val rightRect = RectF(dpadCx + half - blockW, dpadCy - blockH / 2f, dpadCx + half, dpadCy + blockH / 2f)

        drawDpadBlock(canvas, upRect, "dpad_up", 0f)
        drawDpadBlock(canvas, downRect, "dpad_down", 180f)
        drawDpadBlock(canvas, leftRect, "dpad_left", 270f)
        drawDpadBlock(canvas, rightRect, "dpad_right", 90f)
    }

    private fun drawDpadBlock(canvas: Canvas, rect: RectF, key: String, arrowDeg: Float) {
        val pressed = key in pressedButtons
        canvas.drawRoundRect(rect, 8f, 8f, if (pressed) paintDpadPressed else paintDpadBlock)
        canvas.drawRoundRect(rect, 8f, 8f, paintDpadBorder)

        canvas.save()
        val cx = rect.centerX()
        val cy = rect.centerY()
        canvas.rotate(arrowDeg, cx, cy)
        val path = Path()
        val s = rect.width() * 0.22f
        path.moveTo(cx, cy - s)
        path.lineTo(cx - s * 0.6f, cy + s * 0.4f)
        path.lineTo(cx + s * 0.6f, cy + s * 0.4f)
        path.close()
        canvas.drawPath(path, paintDpadArrow)
        canvas.restore()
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
        val lDist = hypot(x - leftStickCx, y - leftStickCy)
        val rDist = hypot(x - rightStickCx, y - rightStickCy)

        if (lDist < leftStickR * 1.15f && lDist <= rDist) {
            leftStickActive = true
            leftStickPointerId = id
            pointerActions[id] = "stick_left"
            updateLeftStick(x, y)
            return
        }
        if (rDist < rightStickR * 1.15f && rDist < lDist) {
            rightStickActive = true
            rightStickPointerId = id
            pointerActions[id] = "stick_right"
            updateRightStick(x, y)
            return
        }

        // === GATILLOS / HOMBROS ===
        if (ltRect.contains(x, y)) { pressButton("lt", id); return }
        if (lbRect.contains(x, y)) { pressButton("lb", id); return }
        if (rbRect.contains(x, y)) { pressButton("rb", id); return }
        if (rtRect.contains(x, y)) { pressButton("rt", id); return }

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
    }

    private fun handleMove(event: MotionEvent) {
        for (i in 0 until event.pointerCount) {
            val id = event.getPointerId(i)
            val x = event.getX(i)
            val y = event.getY(i)
            if (id == leftStickPointerId && leftStickActive) updateLeftStick(x, y)
            else if (id == rightStickPointerId && rightStickActive) updateRightStick(x, y)
        }
    }

    // Deadzone radial para ambos sticks
    private val STICK_DEADZONE = 0.10f

    private fun updateLeftStick(x: Float, y: Float) {
        val dx = x - leftStickCx
        val dy = y - leftStickCy
        val dist = hypot(dx, dy)
        val maxDist = leftStickR

        // Deadzone: si dist < deadzone * maxDist, enviar 0,0
        if (dist < STICK_DEADZONE * maxDist) {
            leftStickX = 0f; leftStickY = 0f
            onInputEvent?.invoke(InputMessage.StickEvent("stick", "left", 0, 0))
            invalidate()
            return
        }

        var nx = dx / maxDist
        var ny = dy / maxDist
        // Clamp a [-1, 1]
        nx = nx.coerceIn(-1f, 1f)
        ny = ny.coerceIn(-1f, 1f)

        leftStickX = nx; leftStickY = ny
        onInputEvent?.invoke(InputMessage.StickEvent("stick", "left", (nx * 32767).toInt(), (-ny * 32767).toInt()))
        invalidate()
    }

    private fun updateRightStick(x: Float, y: Float) {
        val dx = x - rightStickCx
        val dy = y - rightStickCy
        val dist = hypot(dx, dy)
        val maxDist = rightStickR

        if (dist < STICK_DEADZONE * maxDist) {
            rightStickX = 0f; rightStickY = 0f
            onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", 0, 0))
            invalidate()
            return
        }

        var nx = dx / maxDist
        var ny = dy / maxDist
        nx = nx.coerceIn(-1f, 1f)
        ny = ny.coerceIn(-1f, 1f)

        rightStickX = nx; rightStickY = ny
        onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", (nx * 32767).toInt(), (-ny * 32767).toInt()))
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

        val dir: String? = when {
            absDy > absDx && absDy > dpadSize * 0.10f -> if (dy < 0) "dpad_up" else "dpad_down"
            absDx > absDy && absDx > dpadSize * 0.10f -> if (dx < 0) "dpad_left" else "dpad_right"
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
                // Envío inmediato del paquete neutro
                onInputEvent?.invoke(InputMessage.StickEvent("stick", "left", 0, 0))
                // Reenvío de respaldo tras breve delay (anti-drift por pérdida de paquetes)
                postDelayed({ 
                    onInputEvent?.invoke(InputMessage.StickEvent("stick", "left", 0, 0))
                }, 50)
            }
            "stick_right" -> {
                rightStickActive = false
                rightStickPointerId = -1
                rightStickX = 0f; rightStickY = 0f
                // Envío inmediato del paquete neutro
                onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", 0, 0))
                // Reenvío de respaldo tras breve delay
                postDelayed({ 
                    onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", 0, 0))
                }, 50)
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
        // Envío inmediato de paquetes neutros
        onInputEvent?.invoke(InputMessage.StickEvent("stick", "left", 0, 0))
        onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", 0, 0))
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