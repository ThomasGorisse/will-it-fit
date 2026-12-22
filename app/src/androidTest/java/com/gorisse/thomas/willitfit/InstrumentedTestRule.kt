package com.gorisse.thomas.willitfit

import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.rules.Timeout

// Bound the entire test, including Compose's implicit idle waits and activity setup/teardown.
// The longest explicit wait is 60 s for a model, followed by 8 s of frame sampling.
internal fun instrumentedTestRule(inner: TestRule? = null): RuleChain {
    val timeout = RuleChain.outerRule(Timeout.seconds(120))
    return if (inner == null) timeout else timeout.around(inner)
}
