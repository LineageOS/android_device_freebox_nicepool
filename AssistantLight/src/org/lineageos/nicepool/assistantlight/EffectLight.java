/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.nicepool.assistantlight;

import android.graphics.Color;
import android.hardware.lights.Light;
import android.hardware.lights.LightState;
import android.hardware.lights.LightsManager;
import android.hardware.lights.LightsRequest;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Plays effects on a single white light. Use from the main thread only. */
class EffectLight {
    enum Effect {
        OFF(0, 0, 0),
        /** Calm breathing. */
        LISTENING(2000, 0.15, 1),
        /** Quick pulses. */
        THINKING(700, 0.1, 0.8),
        /** A gentle glow. */
        RESPONDING(1400, 0.55, 1);

        private final long mPeriodMs;
        private final double mMin;
        private final double mMax;

        Effect(long periodMs, double min, double max) {
            mPeriodMs = periodMs;
            mMin = min;
            mMax = max;
        }

        /** Returns the perceived brightness, from 0 to 1. */
        private double levelAt(long elapsedMs) {
            if (mPeriodMs == 0) {
                return mMin;
            }
            double phase = 2 * Math.PI * elapsedMs / mPeriodMs;
            return mMin + (mMax - mMin) * (1 - Math.cos(phase)) / 2;
        }
    }

    private static final long FRAME_MS = 40;
    /** How long to fade from the previous effect. */
    private static final long FADE_MS = 300;

    private final LightsManager mLightsManager;
    private final Light mLight;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private LightsManager.LightsSession mSession;
    private Effect mEffect = Effect.OFF;
    private long mEffectStartTime;
    private double mLevel;
    private double mFadeFromLevel;

    EffectLight(LightsManager lightsManager, Light light) {
        mLightsManager = lightsManager;
        mLight = light;
    }

    void play(Effect effect) {
        if (effect == mEffect) {
            return;
        }
        mEffect = effect;
        mEffectStartTime = SystemClock.uptimeMillis();
        mFadeFromLevel = mLevel;
        if (mSession == null) {
            mSession = mLightsManager.openSession();
        }
        update();
    }

    private void update() {
        mHandler.removeCallbacksAndMessages(null);

        long elapsed = SystemClock.uptimeMillis() - mEffectStartTime;
        if (mEffect == Effect.OFF && elapsed >= FADE_MS) {
            // Closing the session turns the light off
            mSession.close();
            mSession = null;
            mLevel = 0;
            return;
        }

        double fade = Math.min(1, (double) elapsed / FADE_MS);
        mLevel = mFadeFromLevel * (1 - fade) + mEffect.levelAt(elapsed) * fade;

        // The eye is more sensitive to changes at low brightness, so square the level
        int value = (int) Math.round(255 * mLevel * mLevel);
        mSession.requestLights(new LightsRequest.Builder()
                .addLight(mLight, new LightState(Color.rgb(value, value, value)))
                .build());
        mHandler.postDelayed(this::update, FRAME_MS);
    }
}
