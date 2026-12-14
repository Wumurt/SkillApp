package com.theskillapp.skillapp.ui.settings

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

class GitHubUpdatesTest : FunSpec({
    test("compares the release tag numerically and ignores extra GitHub fields") {
        GitHubUpdates.evaluate("4.9.9", 200) { """{"tag_name":"v4.10.0","id":123}""" } shouldBe
            UpdateResult.Available("4.10.0", null, null)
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

    test("selects the fork APK and rejects URLs outside its release") {
        val result = GitHubUpdates.evaluate("4.5.0", 200) {
            """
            {"tag_name":"v4.6.0","assets":[
                {"name":"old.apk","browser_download_url":"https://github.com/Wumurt/SkillApp/releases/download/v4.5.0/old.apk","size":300},
                {"name":"bad.apk","browser_download_url":"https://github.com/Someone/Other/releases/download/v4.6.0/bad.apk","size":300},
                {"name":"skillapp-4.6.0.apk","browser_download_url":"https://github.com/Wumurt/SkillApp/releases/download/v4.6.0/skillapp-4.6.0.apk","size":300},
                {"name":"SHA256SUMS.txt","browser_download_url":"https://github.com/Wumurt/SkillApp/releases/download/v4.6.0/SHA256SUMS.txt","size":100}
            ]}
            """.trimIndent()
        } as UpdateResult.Available
        result.apk?.name shouldBe "skillapp-4.6.0.apk"
        result.checksums?.name shouldBe "SHA256SUMS.txt"
    }

    test("reads a checksum for the exact APK file") {
        val expected = "a".repeat(64)
        GitHubUpdates.expectedSha256(sequenceOf(
            "${"b".repeat(64)}  another-skillapp.apk",
            "bad  skillapp.apk",
            "$expected *./skillapp.apk",
        ), "skillapp.apk") shouldBe expected
        GitHubUpdates.expectedSha256(sequenceOf("$expected  other/skillapp.apk"), "skillapp.apk") shouldBe null
    }

    test("writes only a complete download with the expected checksum") {
        val directory = Files.createTempDirectory(
            Path.of(System.getenv("TMPDIR") ?: System.getProperty("java.io.tmpdir")),
            "skillapp-update-test",
        ).toFile()
        val apk = directory.resolve("test.apk")
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        try {
            val progress = mutableListOf<Int>()
            GitHubUpdates.writeVerifiedApk("abc".byteInputStream(), apk, 3, expected) { progress.add(it) }
            apk.readText() shouldBe "abc"
            progress.last() shouldBe 100
            for (size in listOf(2L, 4L)) {
                shouldThrow<IOException> {
                    GitHubUpdates.writeVerifiedApk("abc".byteInputStream(), apk, size, expected) {}
                }
                apk.exists() shouldBe false
            }
            shouldThrow<IOException> {
                GitHubUpdates.writeVerifiedApk("abd".byteInputStream(), apk, 3, expected) {}
            }
            apk.exists() shouldBe false
        } finally {
            directory.deleteRecursively()
        }
    }

    test("manual checks ignore postponement and a new release is not postponed") {
        shouldOfferUpdate(true, "4.6.0", "4.6.0", 10_000, 5_000) shouldBe true
        shouldOfferUpdate(false, "4.6.0", "4.6.0", 10_000, 5_000) shouldBe false
        shouldOfferUpdate(false, "4.7.0", "4.6.0", 10_000, 5_000) shouldBe true
        shouldOfferUpdate(false, "4.6.0", "4.6.0", 10_000, 10_000) shouldBe true
        automaticCheckDue(1, Duration.ofHours(12).toMillis()) shouldBe false
        automaticCheckDue(1, Duration.ofHours(12).toMillis() + 1) shouldBe true
    }
})
