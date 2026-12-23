package com.lukagejak.horizon;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.SparseArray;
import android.view.MotionEvent;
import android.view.View;

import com.tungsten.fcl.control.FCLInput;
import com.tungsten.fcl.control.data.BaseInfoData;
import com.tungsten.fcl.control.data.ButtonEventData;
import com.tungsten.fcl.control.data.ControlButtonData;
import com.tungsten.fcl.control.data.ControlButtonStyle;
import com.tungsten.fcl.control.data.ControlDirectionData;
import com.tungsten.fcl.control.data.ControlDirectionStyle;
import com.tungsten.fcl.control.data.ControlViewGroup;
import com.tungsten.fcl.control.data.DirectionEventData;
import com.tungsten.fcl.setting.Controller;
import com.tungsten.fcl.setting.Controllers;
import com.tungsten.fclauncher.keycodes.FCLKeycodes;
import com.tungsten.fcllibrary.util.ConvertUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Renders FCL's custom controller layout on top of Horizon's NativeActivity and
 * forwards button, joystick, mouse, scroll, and look-delta events through the
 * HorizonActivity JNI bridge into winit / Horizon input.
 */
public class FclHorizonOverlay extends View {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect = new RectF();
    private final RectF tmpRect = new RectF();

    private Controller controller;
    private final List<ControlViewGroup> allGroups = new ArrayList<>();
    private final Set<String> visibleGroupIds = new HashSet<>();

    private boolean fclControlsEnabled = true;
    private boolean buttonsVisible = true;

    private final SparseArray<ActiveButtonTouch> activeButtons = new SparseArray<>();
    private final SparseArray<ActiveDirTouch> activeDirs = new SparseArray<>();
    private final Set<Integer> forwardedPointers = new HashSet<>();
    private final Set<String> toggledButtonIds = new HashSet<>();
    private final Map<Integer, Integer> keyRefCount = new HashMap<>();

    private int pillPointerId = -1;
    private float pillDownX;
    private float pillDownY;
    private boolean pillMoved;

    private static class ActiveButtonTouch {
        final ControlButtonData button;
        final List<Integer> pressedCodes;
        float lastX;
        float lastY;

        ActiveButtonTouch(ControlButtonData button, List<Integer> pressedCodes, float x, float y) {
            this.button = button;
            this.pressedCodes = pressedCodes;
            this.lastX = x;
            this.lastY = y;
        }
    }

    private static class ActiveDirTouch {
        final ControlDirectionData dir;
        final RectF bounds;
        float knobX;
        float knobY;
        boolean w, a, s, d, sprint;

        ActiveDirTouch(ControlDirectionData dir, RectF bounds, float x, float y) {
            this.dir = dir;
            this.bounds = bounds;
            this.knobX = x;
            this.knobY = y;
        }
    }

    public FclHorizonOverlay(Context context, String controllerId) {
        super(context);
        fillPaint.setStyle(Paint.Style.FILL);
        strokePaint.setStyle(Paint.Style.STROKE);
        textPaint.setTextAlign(Paint.Align.CENTER);
        loadController(controllerId);
    }

    private void loadController(String controllerId) {
        try {
            com.tungsten.fclauncher.utils.FCLPath.loadPaths(getContext().getApplicationContext());
            if (!com.tungsten.fcl.control.data.ButtonStyles.isInitialized()) {
                com.tungsten.fcl.control.data.ButtonStyles.init();
            }
            if (!com.tungsten.fcl.control.data.DirectionStyles.isInitialized()) {
                com.tungsten.fcl.control.data.DirectionStyles.init();
            }
            if (!Controllers.isInitialized()) {
                Controllers.init();
            }
            controller = Controllers.findControllerById(controllerId);
            if (controller == null && !Controllers.getControllers().isEmpty()) {
                controller = Controllers.getControllers().get(0);
            }
            allGroups.clear();
            visibleGroupIds.clear();
            if (controller != null) {
                for (ControlViewGroup group : controller.viewGroups()) {
                    if (!group.isDataLoaded()) {
                        controller.loadViewGroupData(group);
                    }
                    allGroups.add(group);
                    if (group.getVisibility() == ControlViewGroup.Visibility.VISIBLE) {
                        visibleGroupIds.add(group.getId());
                    }
                }
                if (visibleGroupIds.isEmpty() && !allGroups.isEmpty()) {
                    visibleGroupIds.add(allGroups.get(0).getId());
                }
            }
        } catch (Throwable ignored) {
            controller = null;
        }
        fclControlsEnabled = controller != null && !allGroups.isEmpty();
        HorizonActivity.nativeFclControlsMode(fclControlsEnabled && buttonsVisible);
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseAll();
        super.onDetachedFromWindow();
    }

    public void releaseAll() {
        for (int i = 0; i < activeButtons.size(); i++) {
            ActiveButtonTouch t = activeButtons.valueAt(i);
            sendCodes(t.pressedCodes, false);
        }
        activeButtons.clear();
        for (int i = 0; i < activeDirs.size(); i++) {
            ActiveDirTouch d = activeDirs.valueAt(i);
            applyDirKeys(d, false, false, false, false, false);
        }
        activeDirs.clear();
        toggledButtonIds.clear();
        keyRefCount.clear();
        invalidate();
    }

    private RectF computeControlRect(BaseInfoData info) {
        int sw = Math.max(getWidth(), 1);
        int sh = Math.max(getHeight(), 1);
        float w;
        float h;
        if (info.getSizeType() == BaseInfoData.SizeType.PERCENTAGE) {
            BaseInfoData.PercentageSize pw = info.getPercentageWidth();
            BaseInfoData.PercentageSize ph = info.getPercentageHeight();
            int rw = pw.getReference() == BaseInfoData.PercentageSize.Reference.SCREEN_WIDTH ? sw : sh;
            int rh = ph.getReference() == BaseInfoData.PercentageSize.Reference.SCREEN_WIDTH ? sw : sh;
            w = rw * (pw.getSize() / 1000f);
            h = rh * (ph.getSize() / 1000f);
        } else {
            w = ConvertUtils.dip2px(getContext(), info.getAbsoluteWidth());
            h = ConvertUtils.dip2px(getContext(), info.getAbsoluteHeight());
        }
        w = Math.max(w, ConvertUtils.dip2px(getContext(), 20));
        h = Math.max(h, ConvertUtils.dip2px(getContext(), 20));
        float x = (sw - w) * (info.getXPosition() / 1000f);
        float y = (sh - h) * (info.getYPosition() / 1000f);
        return new RectF(x, y, x + w, y + h);
    }

    private void updatePillRect() {
        float w = ConvertUtils.dip2px(getContext(), 54);
        float h = ConvertUtils.dip2px(getContext(), 24);
        float x = (getWidth() - w) * 0.5f;
        float y = ConvertUtils.dip2px(getContext(), 6);
        pillRect.set(x, y, x + w, y + h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        updatePillRect();

        if (fclControlsEnabled && buttonsVisible && controller != null) {
            try {
                for (ControlViewGroup group : allGroups) {
                    if (!visibleGroupIds.contains(group.getId())) {
                        continue;
                    }
                    for (ControlDirectionData dir : group.getViewData().directionList()) {
                        drawDirection(canvas, dir);
                    }
                    for (ControlButtonData btn : group.getViewData().buttonList()) {
                        drawButton(canvas, btn);
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // Floating FCL control toggle pill
        fillPaint.setColor(Color.argb(140, 20, 24, 32));
        float r = pillRect.height() * 0.5f;
        canvas.drawRoundRect(pillRect, r, r, fillPaint);
        strokePaint.setColor(Color.argb(180, 180, 200, 255));
        strokePaint.setStrokeWidth(ConvertUtils.dip2px(getContext(), 1));
        canvas.drawRoundRect(pillRect, r, r, strokePaint);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(ConvertUtils.dip2px(getContext(), 11));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float ty = pillRect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(fclControlsEnabled ? "FCL" : "HRZ", pillRect.centerX(), ty, textPaint);
    }

    private void drawButton(Canvas canvas, ControlButtonData btn) {
        RectF rect = computeControlRect(btn.getBaseInfo());
        boolean pressed = toggledButtonIds.contains(btn.getId()) || isButtonPressed(btn);
        ControlButtonStyle style = btn.getStyle();
        int fill = pressed ? style.getFillColorPressed() : style.getFillColor();
        int stroke = pressed ? style.getStrokeColorPressed() : style.getStrokeColor();
        int strokeW = pressed ? style.getStrokeWidthPressed() : style.getStrokeWidth();
        int corner = pressed ? style.getCornerRadiusPressed() : style.getCornerRadius();
        int textColor = pressed ? style.getTextColorPressed() : style.getTextColor();
        int textSize = pressed ? style.getTextSizePressed() : style.getTextSize();

        float rad = ConvertUtils.dip2px(getContext(), corner);
        fillPaint.setColor(fill);
        canvas.drawRoundRect(rect, rad, rad, fillPaint);

        if (strokeW > 0) {
            strokePaint.setColor(stroke);
            strokePaint.setStrokeWidth(ConvertUtils.dip2px(getContext(), strokeW));
            canvas.drawRoundRect(rect, rad, rad, strokePaint);
        }

        String label = btn.getText();
        if (label != null && !label.isEmpty()) {
            textPaint.setColor(textColor);
            textPaint.setTextSize(ConvertUtils.dip2px(getContext(), Math.max(textSize, 10)));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float ty = rect.centerY() - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(label, rect.centerX(), ty, textPaint);
        }
    }

    private void drawDirection(Canvas canvas, ControlDirectionData dir) {
        RectF rect = computeControlRect(dir.getBaseInfo());
        ActiveDirTouch active = findActiveDir(dir);
        ControlDirectionStyle style = dir.getStyle();
        if (style != null && style.getStyleType() == ControlDirectionStyle.Type.ROCKER) {
            ControlDirectionStyle.RockerStyle rs = style.getRockerStyle();
            float bgRad = ConvertUtils.dip2px(getContext(), rs.getBgCornerRadius());
            fillPaint.setColor(rs.getBgFillColor());
            canvas.drawRoundRect(rect, bgRad, bgRad, fillPaint);
            strokePaint.setColor(rs.getBgStrokeColor());
            strokePaint.setStrokeWidth(ConvertUtils.dip2px(getContext(), Math.max(1, rs.getBgStrokeWidth())));
            canvas.drawRoundRect(rect, bgRad, bgRad, strokePaint);

            float kx = active != null ? active.knobX : rect.centerX();
            float ky = active != null ? active.knobY : rect.centerY();
            float kr = Math.min(rect.width(), rect.height()) * 0.22f;
            fillPaint.setColor(rs.getRockerFillColor());
            canvas.drawCircle(kx, ky, kr, fillPaint);
        } else {
            ControlDirectionStyle.ButtonStyle bs = style != null ? style.getButtonStyle() : ControlDirectionStyle.DEFAULT_DIRECTION_STYLE.getButtonStyle();
            float cw = rect.width() / 3f;
            float ch = rect.height() / 3f;
            float rad = ConvertUtils.dip2px(getContext(), bs.getCornerRadius());
            drawDpadCell(canvas, rect.left + cw, rect.top, cw, ch, rad, active != null && active.w, "W", bs);
            drawDpadCell(canvas, rect.left, rect.top + ch, cw, ch, rad, active != null && active.a, "A", bs);
            drawDpadCell(canvas, rect.left + cw, rect.top + 2 * ch, cw, ch, rad, active != null && active.s, "S", bs);
            drawDpadCell(canvas, rect.left + 2 * cw, rect.top + ch, cw, ch, rad, active != null && active.d, "D", bs);
        }
    }

    private void drawDpadCell(Canvas canvas, float x, float y, float w, float h, float rad,
                              boolean pressed, String label, ControlDirectionStyle.ButtonStyle bs) {
        tmpRect.set(x + 2, y + 2, x + w - 2, y + h - 2);
        fillPaint.setColor(pressed ? bs.getFillColorPressed() : bs.getFillColor());
        canvas.drawRoundRect(tmpRect, rad, rad, fillPaint);
        if (bs.getStrokeWidth() > 0) {
            strokePaint.setColor(pressed ? bs.getStrokeColorPressed() : bs.getStrokeColor());
            strokePaint.setStrokeWidth(ConvertUtils.dip2px(getContext(), bs.getStrokeWidth()));
            canvas.drawRoundRect(tmpRect, rad, rad, strokePaint);
        }
        textPaint.setColor(pressed ? bs.getTextColorPressed() : bs.getTextColor());
        textPaint.setTextSize(ConvertUtils.dip2px(getContext(), Math.max(bs.getTextSize(), 10)));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        canvas.drawText(label, tmpRect.centerX(), tmpRect.centerY() - (fm.ascent + fm.descent) * 0.5f, textPaint);
    }

    private boolean isButtonPressed(ControlButtonData btn) {
        for (int i = 0; i < activeButtons.size(); i++) {
            if (activeButtons.valueAt(i).button == btn) {
                return true;
            }
        }
        return false;
    }

    private ActiveDirTouch findActiveDir(ControlDirectionData dir) {
        for (int i = 0; i < activeDirs.size(); i++) {
            if (activeDirs.valueAt(i).dir == dir) {
                return activeDirs.valueAt(i);
            }
        }
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        int pointerId = event.getPointerId(index);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                float x = event.getX(index);
                float y = event.getY(index);
                updatePillRect();
                if (pillRect.contains(x, y)) {
                    pillPointerId = pointerId;
                    pillDownX = x;
                    pillDownY = y;
                    pillMoved = false;
                    return true;
                }
                if (fclControlsEnabled && buttonsVisible && controller != null) {
                    // Check FCL buttons first (top-most first)
                    for (int g = allGroups.size() - 1; g >= 0; g--) {
                        ControlViewGroup group = allGroups.get(g);
                        if (!visibleGroupIds.contains(group.getId())) continue;
                        List<ControlButtonData> btns = group.getViewData().buttonList();
                        for (int i = btns.size() - 1; i >= 0; i--) {
                            ControlButtonData btn = btns.get(i);
                            RectF r = computeControlRect(btn.getBaseInfo());
                            if (r.contains(x, y)) {
                                handleButtonDown(pointerId, btn, x, y);
                                invalidate();
                                return true;
                            }
                        }
                        List<ControlDirectionData> dirs = group.getViewData().directionList();
                        for (int i = dirs.size() - 1; i >= 0; i--) {
                            ControlDirectionData dir = dirs.get(i);
                            RectF r = computeControlRect(dir.getBaseInfo());
                            if (r.contains(x, y)) {
                                ActiveDirTouch ad = new ActiveDirTouch(dir, r, x, y);
                                activeDirs.put(pointerId, ad);
                                updateDirectionTouch(ad, x, y);
                                invalidate();
                                return true;
                            }
                        }
                    }
                }
                forwardedPointers.add(pointerId);
                HorizonActivity.nativeFclTouch(pointerId, 0, x, y);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                boolean handled = false;
                for (int i = 0; i < event.getPointerCount(); i++) {
                    int pid = event.getPointerId(i);
                    float x = event.getX(i);
                    float y = event.getY(i);
                    if (pid == pillPointerId) {
                        if (Math.hypot(x - pillDownX, y - pillDownY) > 12) {
                            pillMoved = true;
                        }
                        handled = true;
                        continue;
                    }
                    ActiveButtonTouch bt = activeButtons.get(pid);
                    if (bt != null) {
                        if (bt.button.getEvent().isPointerFollow()) {
                            float dx = x - bt.lastX;
                            float dy = y - bt.lastY;
                            HorizonActivity.nativeFclLookDelta(dx, dy);
                        }
                        bt.lastX = x;
                        bt.lastY = y;
                        handled = true;
                    }
                    ActiveDirTouch ad = activeDirs.get(pid);
                    if (ad != null) {
                        updateDirectionTouch(ad, x, y);
                        handled = true;
                    }
                    if (forwardedPointers.contains(pid)) {
                        HorizonActivity.nativeFclTouch(pid, 1, x, y);
                        handled = true;
                    }
                }
                if (handled) {
                    invalidate();
                }
                return handled;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                if (pointerId == pillPointerId) {
                    pillPointerId = -1;
                    if (!pillMoved) {
                        showQuickMenu();
                    }
                    return true;
                }
                ActiveButtonTouch bt = activeButtons.get(pointerId);
                if (bt != null) {
                    activeButtons.remove(pointerId);
                    handleButtonUp(bt);
                    invalidate();
                    return true;
                }
                ActiveDirTouch ad = activeDirs.get(pointerId);
                if (ad != null) {
                    activeDirs.remove(pointerId);
                    applyDirKeys(ad, false, false, false, false, false);
                    invalidate();
                    return true;
                }
                if (forwardedPointers.remove(pointerId)) {
                    HorizonActivity.nativeFclTouch(pointerId, 2, event.getX(index), event.getY(index));
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_CANCEL: {
                pillPointerId = -1;
                for (int pid : forwardedPointers) {
                    HorizonActivity.nativeFclTouch(pid, 3, 0f, 0f);
                }
                forwardedPointers.clear();
                if (activeButtons.size() > 0 || activeDirs.size() > 0) {
                    releaseAll();
                    return true;
                }
                return false;
            }
        }
        return false;
    }

    private void handleButtonDown(int pointerId, ControlButtonData btn, float x, float y) {
        ButtonEventData ev = btn.getEvent();
        ButtonEventData.Event press = ev.getPressEvent();
        List<Integer> codes = new ArrayList<>();
        if (press != null) {
            codes.addAll(press.outputKeycodesList());
        }
        if (codes.isEmpty() && ev.getClickEvent() != null) {
            codes.addAll(ev.getClickEvent().outputKeycodesList());
        }
        if (press != null && press.isAutoKeep()) {
            if (toggledButtonIds.contains(btn.getId())) {
                toggledButtonIds.remove(btn.getId());
                sendCodes(codes, false);
            } else {
                toggledButtonIds.add(btn.getId());
                sendCodes(codes, true);
            }
            activeButtons.put(pointerId, new ActiveButtonTouch(btn, new ArrayList<>(), x, y));
        } else {
            sendCodes(codes, true);
            activeButtons.put(pointerId, new ActiveButtonTouch(btn, codes, x, y));
        }
        if (press != null && !press.bindViewGroupList().isEmpty()) {
            for (String gid : press.bindViewGroupList()) {
                if (visibleGroupIds.contains(gid)) {
                    visibleGroupIds.remove(gid);
                } else {
                    visibleGroupIds.add(gid);
                }
            }
        }
    }

    private void handleButtonUp(ActiveButtonTouch bt) {
        if (!bt.pressedCodes.isEmpty()) {
            sendCodes(bt.pressedCodes, false);
        }
    }

    private void updateDirectionTouch(ActiveDirTouch ad, float x, float y) {
        float cx = ad.bounds.centerX();
        float cy = ad.bounds.centerY();
        float maxR = Math.min(ad.bounds.width(), ad.bounds.height()) * 0.45f;
        float dx = x - cx;
        float dy = y - cy;
        float dist = (float) Math.hypot(dx, dy);
        if (dist > maxR && dist > 0.001f) {
            ad.knobX = cx + dx * (maxR / dist);
            ad.knobY = cy + dy * (maxR / dist);
        } else {
            ad.knobX = x;
            ad.knobY = y;
        }
        float normX = maxR > 0 ? dx / maxR : 0f;
        float normY = maxR > 0 ? dy / maxR : 0f;
        DirectionEventData ev = ad.dir.getEvent();
        float dead = ev != null ? Math.max(0.15f, ev.getDeadZone() / 100f) : 0.25f;
        boolean w = normY < -dead;
        boolean s = normY > dead;
        boolean a = normX < -dead;
        boolean d = normX > dead;
        boolean sprint = ev != null && ev.isSwipeSprint() && (-normY) > (ev.getSprintThreshold() / 100f);
        applyDirKeys(ad, w, a, s, d, sprint);
    }

    private void applyDirKeys(ActiveDirTouch ad, boolean w, boolean a, boolean s, boolean d, boolean sprint) {
        if (ad.w != w) {
            ad.w = w;
            sendSingleCode(FCLKeycodes.KEY_W, w);
        }
        if (ad.a != a) {
            ad.a = a;
            sendSingleCode(FCLKeycodes.KEY_A, a);
        }
        if (ad.s != s) {
            ad.s = s;
            sendSingleCode(FCLKeycodes.KEY_S, s);
        }
        if (ad.d != d) {
            ad.d = d;
            sendSingleCode(FCLKeycodes.KEY_D, d);
        }
        if (ad.sprint != sprint) {
            ad.sprint = sprint;
            int sprintKey = ad.dir.getEvent() != null && ad.dir.getEvent().getSprintKeycode() > 0
                    ? ad.dir.getEvent().getSprintKeycode()
                    : FCLKeycodes.KEY_LEFTCTRL;
            sendSingleCode(sprintKey, sprint);
        }
    }

    private void sendCodes(List<Integer> codes, boolean pressed) {
        for (int code : codes) {
            sendSingleCode(code, pressed);
        }
    }

    private void sendSingleCode(int code, boolean pressed) {
        if (code == FCLInput.MOUSE_SCROLL_UP) {
            if (pressed) HorizonActivity.nativeFclScroll(1.0f);
            return;
        }
        if (code == FCLInput.MOUSE_SCROLL_DOWN) {
            if (pressed) HorizonActivity.nativeFclScroll(-1.0f);
            return;
        }
        int count = keyRefCount.getOrDefault(code, 0);
        if (pressed) {
            keyRefCount.put(code, count + 1);
            if (count > 0) return;
        } else {
            int next = Math.max(0, count - 1);
            keyRefCount.put(code, next);
            if (next > 0 || count == 0) return;
        }
        if (code == FCLInput.MOUSE_LEFT) {
            HorizonActivity.nativeFclMouseButton(0, pressed);
        } else if (code == FCLInput.MOUSE_RIGHT) {
            HorizonActivity.nativeFclMouseButton(1, pressed);
        } else if (code == FCLInput.MOUSE_MIDDLE) {
            HorizonActivity.nativeFclMouseButton(2, pressed);
        } else {
            HorizonActivity.nativeFclKey(code, pressed);
        }
    }

    private void showQuickMenu() {
        String[] items = new String[]{
                fclControlsEnabled ? "Chuyển sang bộ nút Horizon" : "Chuyển sang bộ nút FCL",
                buttonsVisible ? "Ẩn các nút FCL" : "Hiện các nút FCL",
                "Chọn nhóm nút FCL..."
        };
        new AlertDialog.Builder(getContext())
                .setTitle("Điều khiển FCL ↔ Horizon")
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        releaseAll();
                        fclControlsEnabled = !fclControlsEnabled;
                        HorizonActivity.nativeFclControlsMode(fclControlsEnabled && buttonsVisible);
                        invalidate();
                    } else if (which == 1) {
                        if (buttonsVisible) releaseAll();
                        buttonsVisible = !buttonsVisible;
                        HorizonActivity.nativeFclControlsMode(fclControlsEnabled && buttonsVisible);
                        invalidate();
                    } else if (which == 2 && !allGroups.isEmpty()) {
                        String[] names = new String[allGroups.size()];
                        boolean[] checked = new boolean[allGroups.size()];
                        for (int i = 0; i < allGroups.size(); i++) {
                            names[i] = allGroups.get(i).getName();
                            checked[i] = visibleGroupIds.contains(allGroups.get(i).getId());
                        }
                        new AlertDialog.Builder(getContext())
                                .setTitle("Nhóm nút FCL")
                                .setMultiChoiceItems(names, checked, (d2, idx, isChecked) -> {
                                    String gid = allGroups.get(idx).getId();
                                    if (isChecked) visibleGroupIds.add(gid);
                                    else visibleGroupIds.remove(gid);
                                    invalidate();
                                })
                                .setPositiveButton("Xong", null)
                                .show();
                    }
                })
                .setNegativeButton("Đóng", null)
                .show();
    }
}
