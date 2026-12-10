/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.nicepool.assistantlight;

import android.app.AppOpsManager;
import android.app.Application;
import android.content.ComponentName;
import android.hardware.lights.Light;
import android.hardware.lights.LightsManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import org.lineageos.nicepool.assistantlight.EffectLight.Effect;

import java.util.List;

/**
 * Shows on the microphone light what the assistant is doing.
 *
 * <p>The Google TV assistant only drives the lights itself after a hotword, not after the remote's
 * button. Follow a query from the outside instead: the assistant listens while it uses the
 * microphone, responds while assistant audio plays, and thinks in between.
 */
public class AssistantLightApp extends Application {
    private static final String TAG = "AssistantLight";

    /** How long to wait for a spoken response: many queries only show something on screen. */
    private static final long THINKING_TIMEOUT_MS = 5000;
    /** Audio shorter than this is a sound effect, not the response. */
    private static final long MIN_RESPONSE_MS = 1000;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mThinkingTimeout = () -> setState(Effect.OFF);

    private EffectLight mLight;
    private Effect mState = Effect.OFF;
    private boolean mPlaying;
    private long mPlayingStartTime;
    private long mThinkingEndTime;

    @Override
    public void onCreate() {
        super.onCreate();

        LightsManager lightsManager = getSystemService(LightsManager.class);
        for (Light light : lightsManager.getLights()) {
            if (light.getType() == Light.LIGHT_TYPE_MICROPHONE) {
                mLight = new EffectLight(lightsManager, light);
                break;
            }
        }
        if (mLight == null) {
            Log.w(TAG, "No microphone light");
            return;
        }

        getSystemService(AppOpsManager.class).startWatchingActive(
                new String[] {AppOpsManager.OPSTR_RECORD_AUDIO}, getMainExecutor(),
                (op, uid, packageName, active) -> {
                    if (isAssistant(packageName)) {
                        onListeningChanged(active);
                    }
                });
        getSystemService(AudioManager.class).registerAudioPlaybackCallback(
                new AudioManager.AudioPlaybackCallback() {
                    @Override
                    public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs) {
                        onPlayingChanged(configs.stream().anyMatch(config -> config.isActive()
                                && config.getAudioAttributes().getUsage()
                                        == AudioAttributes.USAGE_ASSISTANT));
                    }
                }, mHandler);
    }

    private boolean isAssistant(String packageName) {
        String assistant =
                Settings.Secure.getString(getContentResolver(), Settings.Secure.ASSISTANT);
        ComponentName component =
                assistant == null ? null : ComponentName.unflattenFromString(assistant);
        return component != null && component.getPackageName().equals(packageName);
    }

    private void onListeningChanged(boolean listening) {
        if (listening) {
            setState(Effect.LISTENING);
        } else if (mState == Effect.LISTENING) {
            mThinkingEndTime = SystemClock.uptimeMillis() + THINKING_TIMEOUT_MS;
            setState(mPlaying ? Effect.RESPONDING : Effect.THINKING);
        }
    }

    private void onPlayingChanged(boolean playing) {
        if (playing == mPlaying) {
            return;
        }
        mPlaying = playing;

        long now = SystemClock.uptimeMillis();
        if (playing) {
            mPlayingStartTime = now;
            // Ignore assistant audio that doesn't follow a query
            if (mState == Effect.THINKING) {
                setState(Effect.RESPONDING);
            }
        } else if (mState == Effect.RESPONDING) {
            boolean responded = now - mPlayingStartTime >= MIN_RESPONSE_MS;
            setState(responded || now >= mThinkingEndTime ? Effect.OFF : Effect.THINKING);
        }
    }

    private void setState(Effect state) {
        if (state != mState) {
            Log.d(TAG, mState + " -> " + state);
        }
        mState = state;
        mHandler.removeCallbacks(mThinkingTimeout);
        if (state == Effect.THINKING) {
            mHandler.postAtTime(mThinkingTimeout, mThinkingEndTime);
        }
        mLight.play(state);
    }
}
