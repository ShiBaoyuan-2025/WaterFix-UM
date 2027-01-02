package com.um.waterfix

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.action.ViewActions.typeText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.um.waterfix.m1_auth.LoginActivity
import com.um.waterfix.m2_report.ReportFormActivity
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Section4UiTest {

    @Test
    fun loginEmptyInput_staysOnLoginScreen() {
        ActivityScenario.launch(LoginActivity::class.java)

        onView(withId(R.id.buttonLogin)).perform(click())
        onView(withId(R.id.buttonLogin)).check(matches(isDisplayed()))
    }

    @Test
    fun loginInvalidEmail_staysOnLoginScreen() {
        ActivityScenario.launch(LoginActivity::class.java)

        onView(withId(R.id.editEmail)).perform(typeText("invalid-email"))
        closeSoftKeyboard()
        onView(withId(R.id.buttonLogin)).perform(click())
        onView(withId(R.id.buttonLogin)).check(matches(isDisplayed()))
    }

    @Test
    fun reportFormEmptyFields_showsValidationErrors() {
        ActivityScenario.launch(ReportFormActivity::class.java)

        onView(withId(R.id.btnSubmitReport)).perform(scrollTo(), click())

        onView(withText("Title is required")).perform(scrollTo()).check(matches(isDisplayed()))
        onView(withText("Category is required")).perform(scrollTo()).check(matches(isDisplayed()))
        onView(withText("Description is required")).perform(scrollTo()).check(matches(isDisplayed()))
        onView(withId(R.id.tvPhotoError)).perform(scrollTo()).check(matches(isDisplayed()))
    }
}
