package com.stradaos.launcher;

import androidx.multidex.MultiDexApplication;

/** Needed on Android 4.x (minSdk 16) to load the extra dex files of the in-window player. */
public final class KsApp extends MultiDexApplication {
}
