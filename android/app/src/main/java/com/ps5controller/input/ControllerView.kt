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
    private val colorTrigger = Color.parseColor("#9E9E9E")       // gris neutro claro
    private val colorTriggerPressed = Color.parseColor("#5C5C5C") // gris oscuro al presionar
    private val colorTriggerText = Color.parseColor("#111111")    // texto negro
    private val colorABXY_Y = Color.parseColor("#FFD700")         // amarillo
    private val colorABXY_B = Color.parseColor("#FF3333")         // rojo
    private val colorABXY_A = Color.parseColor("#33CC33")         // verde
    private val colorABXY_X = Color.parseColor("#3399FF")         // azul
    private val colorABXYText = Color.parseColor("#111111")       // texto negro
    private val colorABXYBorder = Color.parseColor("#444444")
    private val colorStickRing = Color.parseColor("#FFFFFF")      // anillo blanco
    private val colorStickCore = Color.parseColor("#8A8A8A")      // núcleo gris
    private val colorStickCoreActive = Color.parseColor("#00D4FF")
    private val colorStickLabel = Color.parseColor("#111111")     // texto negro dentro
    private val colorSystem = Color.parseColor("#9E9E9E")         // cápsulas grises claras
    private val colorSystemPressed = Color.parseColor("#5C5C5C")
    private val colorSystemText = Color.parseColor("#111111")     // texto negro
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

    // Gatillos - dos columnas por esquina (landscape)
    private var rtRect = RectF(); private var rbRect = RectF()
    private var ltRect = RectF(); private var lbRect = RectF()

    // ABXY (rombo centro-izquierda)
    private var yCx = 0f; private var yCy = 0f
    private var bCx = 0f; private var bCy = 0f
    private var aCx = 0f; private var aCy = 0f
    private var xCx = 0f; private var xCy = 0f
    private var abxyR = 0f

    // Sticks (R arriba-derecha, L centro-abajo)
    private var rightStickCx = 0f; private var rightStickCy = 0f; private var rightStickR = 0f
    private var leftStickCx = 0f; private var leftStickCy = 0f; private var leftStickR = 0f

    // Sistema (borde derecho): cápsulas START/SELECT
    private var startRect = RectF(); private var selectRect = RectF()

    // D-pad (esquina inferior derecha)
    private var dpadCx = 0f; private var dpadCy = 0f; private var dpadSize = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        this.w = w.toFloat(); this.h = h.toFloat()
        computeLayout()
    }

    private fun computeLayout() {
        // === GATILLOS SUPERIORES (RT, RB) - esquina superior izquierda ===
        // left: 1%–13%, top: 2%–34%, dos bloques altos verticales juntos
        val trigBlockW = w * 0.06f  // cada bloque ~6% de ancho
        val trigBlockH = h * 0.32f  // ~32% de alto (2% a 34%)
        val trigTop = h * 0.02f
        val trigLeft = w * 0.01f

        rtRect = RectF(trigLeft, trigTop, trigLeft + trigBlockW, trigTop + trigBlockH)
        rbRect = RectF(trigLeft + trigBlockW + w * 0.005f, trigTop, trigLeft + trigBlockW * 2 + w * 0.005f, trigTop + trigBlockH)

        // === GATILLOS INFERIORES (LT, LB) - esquina inferior izquierda ===
        // left: 1%–13%, bottom: 2%–34% (espejo de superiores)
        val trigBottom = h * 0.98f
        ltRect = RectF(trigLeft, trigBottom - trigBlockH, trigLeft + trigBlockW, trigBottom)
        lbRect = RectF(trigLeft + trigBlockW + w * 0.005f, trigBottom - trigBlockH, trigLeft + trigBlockW * 2 + w * 0.005f, trigBottom)

        // === ROMBO ABXY - desplazado arriba-izquierda ===
        // centerX: 25%, centerY: 36%, más compacto
        abxyR = minOf(w, h) * 0.045f
        val abxyCx = w * 0.25f
        val abxyCy = h * 0.36f
        val abxySpread = minOf(w, h) * 0.065f  // separación compacta

        yCx = abxyCx - abxySpread; yCy = abxyCy          // izquierda - amarillo
        bCx = abxyCx; bCy = abxyCy - abxySpread           // arriba - rojo
        aCx = abxyCx + abxySpread; aCy = abxyCy           // derecha - verde
        xCx = abxyCx; xCy = abxyCy + abxySpread           // abajo - azul

        // === STICK L - abajo a la izquierda-centro ===
        // centerX: 34%, centerY: 74%
        leftStickR = minOf(w, h) * 0.09f
        leftStickCx = w * 0.34f
        leftStickCy = h * 0.74f

        // === STICK R - arriba a la derecha ===
        // centerX: 68%, centerY: 30%
        rightStickR = minOf(w, h) * 0.09f
        rightStickCx = w * 0.68f
        rightStickCy = h * 0.30f

        // === START / SELECT - borde derecho media-baja ===
        // right: 1.5%, top: 52%–74%, dos cápsulas apiladas y estrechas
        val sysW = w * 0.035f  // más estrechas
        val sysH = h * 0.10f
        val sysX = w * 0.985f - sysW  // right: 1.5%
        val sysTop1 = h * 0.52f
        val sysTop2 = sysTop1 + sysH + h * 0.01f  // gap de 1%

        startRect = RectF(sysX, sysTop1, sysX + sysW, sysTop1 + sysH)
        selectRect = RectF(sysX, sysTop2, sysX + sysW, sysTop2 + sysH)

        // === D-PAD - esquina inferior derecha ===
        // right: 3%, bottom: 4%
        dpadSize = minOf(w, h) * 0.18f
        dpadCx = w * 0.97f - dpadSize / 2f  // right: 3%
        dpadCy = h * 0.96f - dpadSize / 2f   // bottom: 4%
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, w, h, paintBg)

        drawTriggers(canvas)
        drawABXY(canvas)
        drawSticks(canvas)
        drawSystem(canvas)
        drawDpad(canvas)
    }

    // --- GATILLOS ---
    private fun drawTriggers(canvas: Canvas) {
        drawTrigger(canvas, rtRect, "RT", "rt" in pressedButtons)
        drawTrigger(canvas, rbRect, "RB", "rb" in pressedButtons)
        drawTrigger(canvas, ltRect, "LT", "lt" in pressedButtons)
        drawTrigger(canvas, lbRect, "LB", "lb" in pressedButtons)
    }

    private fun drawTrigger(canvas: Canvas, rect: RectF, label: String, pressed: Boolean) {
        canvas.drawRoundRect(rect, 20f, 20f, if (pressed) paintTriggerPressed else paintTrigger)
        // Rotar etiqueta 90° antihorario
        canvas.save()
        canvas.rotate(-90f, rect.centerX(), rect.centerY())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorTriggerText
            textAlign = Paint.Align.CENTER
            textSize = minOf(rect.width(), rect.height()) * 0.35f
            isFakeBoldText = true
        }
        canvas.drawText(label, rect.centerX(), rect.centerY() + p.textSize / 3f, p)
        canvas.restore()
    }

    // --- ABXY ---
    private fun drawABXY(canvas: Canvas) {
        drawABXYBtn(canvas, yCx, yCy, colorABXY_Y, "Y", "y" in pressedButtons)
        drawABXYBtn(canvas, bCx, bCy, colorABXY_B, "B", "b" in pressedButtons)
        drawABXYBtn(canvas, aCx, aCy, colorABXY_A, "A", "a" in pressedButtons)
        drawABXYBtn(canvas, xCx, xCy, colorABXY_X, "X", "x" in pressedButtons)
    }

    private fun drawABXYBtn(canvas: Canvas, cx: Float, cy: Float, btnColor: Int, label: String, pressed: Boolean) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (pressed) brighten(btnColor, 70) else btnColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, abxyR, fill)
        canvas.drawCircle(cx, cy, abxyR, paintABXYBorder)
        // Letra rotada 90° antihorario
        canvas.save()
        canvas.rotate(-90f, cx, cy)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorABXYText
            textAlign = Paint.Align.CENTER
            textSize = abxyR * 1.1f
            isFakeBoldText = true
        }
        canvas.drawText(label, cx, cy + p.textSize / 3f, p)
        canvas.restore()
    }

    private val paintABXYBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorABXYBorder; style = Paint.Style.STROKE; strokeWidth = 3f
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
        // Núcleo desplazado
        val innerR = r * 0.42f
        val nx = cx + sx * r * 0.5f
        val ny = cy + sy * r * 0.5f
        canvas.drawCircle(nx, ny, innerR, if (active) paintStickCoreActive else paintStickCore)
        // Letra pequeña rotada 90° dentro del núcleo
        canvas.save()
        canvas.rotate(-90f, nx, ny)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorStickLabel
            textAlign = Paint.Align.CENTER
            textSize = innerR * 0.8f
            isFakeBoldText = true
        }
        canvas.drawText(label, nx, ny + p.textSize / 3f, p)
        canvas.restore()
    }

    // --- SISTEMA (cápsulas/píldoras) ---
    private fun drawSystem(canvas: Canvas) {
        drawCapsule(canvas, startRect, "START", "start" in pressedButtons)
        drawCapsule(canvas, selectRect, "SELECT", "select" in pressedButtons)
    }

    private fun drawCapsule(canvas: Canvas, rect: RectF, label: String, pressed: Boolean) {
        val radius = rect.height() / 2f
        canvas.drawRoundRect(rect, radius, radius, if (pressed) paintSystemPressed else paintSystem)
        // Texto rotado 90° antihorario
        canvas.save()
        canvas.rotate(-90f, rect.centerX(), rect.centerY())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSystemText
            textAlign = Paint.Align.CENTER
            textSize = rect.width() * 0.55f
            isFakeBoldText = true
        }
        canvas.drawText(label, rect.centerX(), rect.centerY() + p.textSize / 3f, p)
        canvas.restore()
    }

    // --- D-PAD ---
    private fun drawDpad(canvas: Canvas) {
        val half = dpadSize / 2f
        val blockW = dpadSize * 0.40f
        val blockH = dpadSize * 0.40f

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
        // Ejes normales: dx derecho = +, dy abajo = + (sin inversión)
        val dx = x - rightStickCx
        val dy = y - rightStickCy
        val dist = hypot(dx, dy)
        val maxDist = rightStickR

        if (dist > maxDist) {
            rightStickX = dx / dist
            rightStickY = dy / dist
        } else {
            rightStickX = dx / maxDist
            rightStickY = dy / maxDist
        }
        onInputEvent?.invoke(InputMessage.StickEvent("stick", "right", (rightStickX * 32767).toInt(), (rightStickY * 32767).toInt()))
        invalidate()
    }

    private fun updateLeftStick(x: Float, y: Float) {
        val dx = x - leftStickCx
        val dy = y - leftStickCy
        val dist = hypot(dx, dy)
        val maxDist = leftStickR

        if (dist > maxDist) {
            leftStickX = dx / dist
            leftStickY = dy / dist
        } else {
            leftStickX = dx / maxDist
            leftStickY = dy / maxDist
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