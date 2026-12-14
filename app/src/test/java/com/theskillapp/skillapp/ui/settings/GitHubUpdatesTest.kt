package com.theskillapp.skillapp.ui.settings

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.IOException

class GitHubUpdatesTest : FunSpec({
    test("compares the release tag numerically and ignores extra GitHub fields") {
        GitHubUpdates.evaluate("4.9.9", 200) { """{"tag_name":"v4.10.0","id":123}""" } shouldBe
            UpdateResult.Available("4.10.0")
    }

    test("reports an equal or older release as up to date") {
        GitHubUpdates.evaluate("4.5.0", 200) { """{"tag_name":"4.5.0"}""" } shouldBe UpdateResult.UpToDate
        GitHubUpdates.evaluate("4.5.0", 200) { """{"tag_name":"v3.10.0"}""" } shouldBe UpdateResult.UpToDate
    }

    test("reports no public release for 404, drafts, and prereleases") {
        GitHubUpdates.evaluate("4.5.0", 404) { error("Unexpected response read") } shouldBe UpdateResult.NoPublicRelease
        GitHubUpdates.evaluate("4.5.0", 200) { """{"tag_name":"v5.0.0","draft":true}""" } shouldBe
            UpdateResult.NoPublicRelease
        GitHubUpdates.evaluate("4.5.0", 200) { """{"tag_name":"v5.0.0-beta","prerelease":true}""" } shouldBe
            UpdateResult.NoPublicRelease
    }

    test("fails on rate limits, server errors, and malformed tags") {
        shouldThrow<IOException> { GitHubUpdates.evaluate("4.5.0", 429) { error("Unexpected response read") } }
        shouldThrow<IOException> { GitHubUpdates.evaluate("4.5.0", 503) { error("Unexpected response read") } }
        shouldThrow<IOException> { GitHubUpdates.evaluate("4.5.0", 200) { """{"tag_name":"release"}""" } }
    }
})
