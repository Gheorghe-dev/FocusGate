package com.focusgate

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import dagger.hilt.android.testing.HiltTestApplication

/**
 * The instrumentation runner of FocusGate.
 *
 * It swaps the production application for [HiltTestApplication] so that the instrumented
 * tests can inject their own dependencies.
 */
class FocusGateTestRunner : AndroidJUnitRunner() {

    override fun newApplication(
        classLoader: ClassLoader?,
        className: String?,
        context: Context?,
    ): Application = super.newApplication(classLoader, HiltTestApplication::class.java.name, context)
}
