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
    private val colorBg = Color.parseColor("#0A0A1A")
    private val colorButton = Color.parseColor("#1A1A3A")
    private val colorButtonPressed = Color.parseColor("#0070D1")
    private val colorStick = Color.parseColor("#222244")
    private val colorStickRing = Color.parseColor("#3A3A6A")
    private val colorStickActive = Color.parseColor("#00D4FF")
    private val colorDpad = Color.parseColor("#1A1A3A")
    private val colorDpadPressed = Color.parseColor("#0070D1")
    private val colorTouchpad = Color.parseColor("#151530")
    private val colorText = Color.parseColor("#888888")
    private val colorTextActive = Color.parseColor("#FFFFFF")

    // Paints
    private val paintBg = Paint().apply { color = colorBg; style = Paint.Style.FILL }
    private val paintBtnText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorText; textAlign = Paint.Align.CENTER; textSize = 32f; isFakeBoldText = true
    }
    private val paintStickOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStick; style = Paint.Style.FILL }
    private val paintStickRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickRing; style = Paint.Style.STROKE; strokeWidth = 4f }
    private val paintStickInner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorStickActive; style = Paint.Style.FILL }
    private val paintDpad = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorDpad; style = Paint.Style.FILL }
    private val paintTouchpad = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorTouchpad; style = Paint.Style.FILL }
    private val paintLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorText; textAlign = Paint.Align.CENTER; textSize = 18f }

    // Estado
    private val pressedButtons = mutableSetOf<String>()
    private var leftStickX = 0f; private var leftStickY = 0f
    private var rightStickX = 0f; private var rightStickY = 0f
    private var leftStickActive = false; private var rightStickActive = false
    private var leftStickPointerId = -1; private var rightStickPointerId = -1

    // Geometría
    private var w = 0f; private var h = 0f
    private var leftStickCx = 0f; private var leftStickCy = 0f; private var leftStickR = 0f
    private var rightStickCx = 0f; private var rightStickCy = 0f; private var rightStickR = 0f
    private var btnCrossCx = 0f; private var btnCrossCy = 0f
    private var btnCircleCx = 0f; private var btnCircleCy = 0f
    private var btnSquareCx = 0f; private var btnSquareCy = 0f
    private var btnTriangleCx = 0f; private var btnTriangleCy = 0f
    private var faceBtnR = 0f
    private var dpadCx = 0f; private var dpadCy = 0f; private var dpadSize = 0f
    private var l1Rect = RectF(); private var r1Rect = RectF()
    private var l2Rect = RectF(); private var r2Rect = RectF()
    private var touchpadRect = RectF()
    private var shareCx = 0f; private var shareCy = 0f
    private var optionsCx = 0f; private var optionsCy = 0f
    private var psCx = 0f; private var psCy = 0f
    private var smallBtnR = 0f
    private var l3Rect = RectF(); private var r3Rect = RectF()
    private var dividerX = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        this.w = w.toFloat(); this.h = h.toFloat()
        computeLayout()
    }

    private fun computeLayout() {
        val halfW = w / 2f
        val cx = w / 2f
        val cy = h / 2f
        val unit = minOf(w, h) * 0.065f

        // Divisor visual de mitades
        val dividerX = cx

        // === MITAD IZQUIERDA (L1/L2/L3, Stick Izq, D-Pad) ===
        // L1 - esquina superior izquierda
        val shoulderW = halfW * 0.45f
        val shoulderH = h * 0.10f
        val shoulderY = h * 0.03f
        val shoulderGap = h * 0.02f

        l1Rect = RectF(halfW * 0.05f, shoulderY, halfW * 0.05f + shoulderW, shoulderY + shoulderH)
        l2Rect = RectF(l1Rect.left, l1Rect.bottom + shoulderGap, l1Rect.right, l1Rect.bottom + shoulderGap + shoulderH * 1.3f)

        // Stick Izquierdo - centro-izquierda, zona media
        leftStickR = unit * 3.2f
        leftStickCx = halfW * 0.30f
        leftStickCy = cy + h * 0.05f

        // L3 - debajo del stick izquierdo
        val stickBtnW = unit * 2.4f
        val stickBtnH = unit * 1.2f
        l3Rect = RectF(
            leftStickCx - stickBtnW / 2f,
            leftStickCy + leftStickR + unit * 0.4f,
            leftStickCx + stickBtnW / 2f,
            leftStickCy + leftStickR + unit * 0.4f + stickBtnH
        )

        // D-Pad - zona superior-media izquierda, entre L2 y stick
        dpadSize = unit * 3.8f
        dpadCx = halfW * 0.70f
        dpadCy = cy - h * 0.02f

        // === MITAD DERECHA (R1/R2/R3, Stick Der, △○✕□) ===
        // R1 - esquina superior derecha
        r1Rect = RectF(w - halfW * 0.05f - shoulderW, shoulderY, w - halfW * 0.05f, shoulderY + shoulderH)
        r2Rect = RectF(r1Rect.left, r1Rect.bottom + shoulderGap, r1Rect.right, r1Rect.bottom + shoulderGap + shoulderH * 1.3f)

        // Stick Derecho - centro-derecha, zona media
        rightStickR = unit * 3.2f
        rightStickCx = w - halfW * 0.30f
        rightStickCy = cy + h * 0.05f

        // R3 - debajo del stick derecho
        r3Rect = RectF(
            rightStickCx - stickBtnW / 2f,
            rightStickCy + rightStickR + unit * 0.4f,
            rightStickCx + stickBtnW / 2f,
            rightStickCy + rightStickR + unit * 0.4f + stickBtnH
        )

        // Botones de Cara (△ ○ ✕ □) - zona superior derecha, en cruz
        faceBtnR = unit * 1.6f
        val faceCx = w - halfW * 0.28f
        val faceCy = cy - h * 0.15f
        val faceSpread = unit * 2.4f

        btnTriangleCx = faceCx
        btnTriangleCy = faceCy - faceSpread
        btnCircleCx = faceCx + faceSpread
        btnCircleCy = faceCy
        btnCrossCx = faceCx
        btnCrossCy = faceCy + faceSpread
        btnSquareCx = faceCx - faceSpread
        btnSquareCy = faceCy

        // === CENTRO (Touchpad + Share + Options + PS) ===
        // Touchpad - franja central delgada
        val tpW = halfW * 0.35f
        val tpH = h * 0.14f
        touchpadRect = RectF(cx - tpW / 2f, cy - tpH / 2f, cx + tpW / 2f, cy + tpH / 2f)

        // Botones pequeños - lado izquierdo del touchpad
        smallBtnR = unit * 1.0f
        shareCx = touchpadRect.left - unit * 1.6f
        shareCy = cy - unit * 0.3f
        optionsCx = touchpadRect.right + unit * 1.6f
        optionsCy = cy - unit * 0.3f
        psCx = cx
        psCy = touchpadRect.bottom + unit * 1.8f

        // Guardar referencia al divisor para dibujarlo
        this.dividerX = dividerX
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, w, h, paintBg)

        // Dibujar divisor de mitades
        val paintDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2A4A")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawLine(dividerX, 0f, dividerX, h, paintDivider)

        // Etiquetas de zona
        val paintZone = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#333355")
            textAlign = Paint.Align.CENTER
            textSize = 12f
        }
        canvas.drawText("IZQUIERDA", w * 0.25f, 16f, paintZone)
        canvas.drawText("DERECHA", w * 0.75f, 16f, paintZone)

        drawShoulders(canvas)
        drawFaceButtons(canvas)
        drawDpad(canvas)
        drawSticks(canvas)
        drawTouchpad(canvas)
        drawSmallButtons(canvas)
    }

    private fun drawShoulders(canvas: Canvas) {
        drawRoundedBtn(canvas, l1Rect, "L1", "l1" in pressedButtons)
        drawRoundedBtn(canvas, r1Rect, "R1", "r1" in pressedButtons)
        drawRoundedBtn(canvas, l2Rect, "L2", "l2" in pressedButtons)
        drawRoundedBtn(canvas, r2Rect, "R2", "r2" in pressedButtons)
    }

    private fun drawFaceButtons(canvas: Canvas) {
        drawCircleBtn(canvas, btnTriangleCx, btnTriangleCy, faceBtnR, "△", "triangle" in pressedButtons)
        drawCircleBtn(canvas, btnCircleCx, btnCircleCy, faceBtnR, "○", "circle" in pressedButtons)
        drawCircleBtn(canvas, btnCrossCx, btnCrossCy, faceBtnR, "✕", "cross" in pressedButtons)
        drawCircleBtn(canvas, btnSquareCx, btnSquareCy, faceBtnR, "□", "square" in pressedButtons)
    }

    private fun drawDpad(canvas: Canvas) {
        val half = dpadSize / 2f
        val arm = dpadSize * 0.35f
        canvas.drawRoundRect(dpadCx - half, dpadCy - half, dpadCx + half, dpadCy + half, dpadSize * 0.15f, dpadSize * 0.15f, paintDpad)
        val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if ("dpad_up" in pressedButtons) colorDpadPressed else colorText; style = Paint.Style.FILL }
        drawTriangle(canvas, dpadCx, dpadCy - half * 0.6f, arm * 0.5f, 0f, ap)
        ap.color = if ("dpad_down" in pressedButtons) colorDpadPressed else colorText
        drawTriangle(canvas, dpadCx, dpadCy + half * 0.6f, arm * 0.5f, 180f, ap)
        ap.color = if ("dpad_left" in pressedButtons) colorDpadPressed else colorText
        drawTriangle(canvas, dpadCx - half * 0.6f, dpadCy, arm * 0.5f, 270f, ap)
        ap.color = if ("dpad_right" in pressedButtons) colorDpadPressed else colorText
        drawTriangle(canvas, dpadCx + half * 0.6f, dpadCy, arm * 0.5f, 90f, ap)
    }

    private fun drawSticks(canvas: Canvas) {
        // Left stick
        canvas.drawCircle(leftStickCx, leftStickCy, leftStickR, paintStickOuter)
        canvas.drawCircle(leftStickCx, leftStickCy, leftStickR, paintStickRing)
        val lx = leftStickCx + leftStickX * leftStickR * 0.5f
        val ly = leftStickCy + leftStickY * leftStickR * 0.5f
        paintStickInner.color = if (leftStickActive) colorStickActive else colorStickRing
        canvas.drawCircle(lx, ly, leftStickR * 0.4f, paintStickInner)

        // Right stick
        canvas.drawCircle(rightStickCx, rightStickCy, rightStickR, paintStickOuter)
        canvas.drawCircle(rightStickCx, rightStickCy, rightStickR, paintStickRing)
        val rx = rightStickCx + rightStickX * rightStickR * 0.5f
        val ry = rightStickCy + rightStickY * rightStickR * 0.5f
        paintStickInner.color = if (rightStickActive) colorStickActive else colorStickRing
        canvas.drawCircle(rx, ry, rightStickR * 0.4f, paintStickInner)

        // L3/R3
        drawRoundedBtn(canvas, l3Rect, "L3", "l3" in pressedButtons)
        drawRoundedBtn(canvas, r3Rect, "R3", "r3" in pressedButtons)
    }

    private fun drawTouchpad(canvas: Canvas) {
        canvas.drawRoundRect(touchpadRect, 20f, 20f, paintTouchpad)
        canvas.drawText("Touchpad", touchpadRect.centerX(), touchpadRect.centerY() + 6f, paintLabel)
    }

    private fun drawSmallButtons(canvas: Canvas) {
        drawCircleBtn(canvas, shareCx, shareCy, smallBtnR, "⧉", "share" in pressedButtons)
        drawCircleBtn(canvas, optionsCx, optionsCy, smallBtnR, "☰", "options" in pressedButtons)
        drawCircleBtn(canvas, psCx, psCy, smallBtnR * 1.3f, "PS", "ps" in pressedButtons)
    }

    private fun drawRoundedBtn(canvas: Canvas, rect: RectF, label: String, pressed: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (pressed) colorButtonPressed else colorButton; style = Paint.Style.FILL }
        canvas.drawRoundRect(rect, 16f, 16f, p)
        paintBtnText.color = if (pressed) colorTextActive else colorText
        canvas.drawText(label, rect.centerX(), rect.centerY() + paintBtnText.textSize / 3f, paintBtnText)
    }

    private fun drawCircleBtn(canvas: Canvas, cx: Float, cy: Float, r: Float, label: String, pressed: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (pressed) colorButtonPressed else colorButton; style = Paint.Style.FILL }
        canvas.drawCircle(cx, cy, r, p)
        paintBtnText.color = if (pressed) colorTextActive else colorText
        canvas.drawText(label, cx, cy + paintBtnText.textSize / 3f, paintBtnText)
    }

    private fun drawTriangle(canvas: Canvas, cx: Float, cy: Float, size: Float, rotation: Float, paint: Paint) {
        canvas.save()
        canvas.rotate(rotation, cx, cy)
        val path = android.graphics.Path()
        path.moveTo(cx, cy - size)
        path.lineTo(cx - size * 0.866f, cy + size * 0.5f)
        path.lineTo(cx + size * 0.866f, cy + size * 0.5f)
        path.close()
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> handleTouch(event, true)
            MotionEvent.ACTION_POINTER_DOWN -> handleTouch(event, true, event.actionIndex)
            MotionEvent.ACTION_MOVE -> handleMove(event)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handleTouch(event, false)
            MotionEvent.ACTION_POINTER_UP -> handleTouch(event, false, event.actionIndex)
        }
        return true
    }

    private fun handleTouch(event: MotionEvent, isDown: Boolean, index: Int = 0) {
        val x = event.getX(index)
        val y = event.getY(index)
        val id = event.getPointerId(index)

        // === STICKS (verificar ANTES que otros elementos, con detección precisa) ===
        val leftDist = hypot(x - leftStickCx, y - leftStickCy)
        val rightDist = hypot(x - rightStickCx, y - rightStickCy)

        // Solo activar el stick si estamos realmente cerca (no 1.3x)
        if (leftDist < leftStickR * 1.1f && leftDist <= rightDist) {
            if (isDown) {
                leftStickActive = true
                leftStickPointerId = id
                updateLeftStick(x, y)
            }
            return
        }
        if (rightDist < rightStickR * 1.1f && rightDist < leftDist) {
            if (isDown) {
                rightStickActive = true
                rightStickPointerId = id
                updateRightStick(x, y)
            }
            return
        }

        // === BOTONES DE CARA ===
        if (checkCircle(x, y, btnTriangleCx, btnTriangleCy, faceBtnR)) { toggleButton("triangle", isDown); return }
        if (checkCircle(x, y, btnCircleCx, btnCircleCy, faceBtnR)) { toggleButton("circle", isDown); return }
        if (checkCircle(x, y, btnCrossCx, btnCrossCy, faceBtnR)) { toggleButton("cross", isDown); return }
        if (checkCircle(x, y, btnSquareCx, btnSquareCy, faceBtnR)) { toggleButton("square", isDown); return }

        // === D-PAD ===
        if (checkDpad(x, y)) { handleDpadTouch(x, y, isDown); return }

        // === HOMBROS ===
        if (l1Rect.contains(x, y)) { toggleButton("l1", isDown); return }
        if (r1Rect.contains(x, y)) { toggleButton("r1", isDown); return }
        if (l2Rect.contains(x, y)) { toggleButton("l2", isDown); return }
        if (r2Rect.contains(x, y)) { toggleButton("r2", isDown); return }

        // === L3/R3 ===
        if (l3Rect.contains(x, y)) { toggleButton("l3", isDown); return }
        if (r3Rect.contains(x, y)) { toggleButton("r3", isDown); return }

        // === BOTONES PEQUEÑOS ===
        if (checkCircle(x, y, shareCx, shareCy, smallBtnR)) { toggleButton("share", isDown); return }
        if (checkCircle(x, y, optionsCx, optionsCy, smallBtnR)) { toggleButton("options", isDown); return }
        if (checkCircle(x, y, psCx, psCy, smallBtnR * 1.3f)) { toggleButton("ps", isDown); return }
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

    private fun updateRightStick(x: Float, y: Float) {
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

    private fun handleDpadTouch(x: Float, y: Float, isDown: Boolean) {
        val dx = x - dpadCx
        val dy = y - dpadCy
        val absDx = abs(dx)
        val absDy = abs(dy)

        val dir: String? = when {
            absDy > absDx && absDy > dpadSize * 0.15f -> if (dy < 0) "dpad_up" else "dpad_down"
            absDx > absDy && absDx > dpadSize * 0.15f -> if (dx < 0) "dpad_left" else "dpad_right"
            else -> null
        }
        dir?.let { toggleButton(it, isDown) }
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