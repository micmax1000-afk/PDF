package com.micmax.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {
    private val json = """
        {"tag_name":"v1.4.0-b1015","name":"PDF e fogli 1.4.0 (build 1015)","body":"Novità",
         "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt","size":10},
                   {"name":"pdf-e-fogli.apk","browser_download_url":"https://x/pdf-e-fogli.apk","size":12781397}]}
    """.trimIndent()

    @Test fun numeroDiBuildDalTag() {
        assertEquals(1015, UpdateLogic.codeFromTag("v1.4.0-b1015"))
        assertEquals(1016, UpdateLogic.codeFromTag("v1.4.0-prova-b1016"))
        assertNull(UpdateLogic.codeFromTag("v1.4.0"))
    }

    @Test fun leggeLaRelease() {
        val r = UpdateLogic.parseRelease(json)!!
        assertEquals(1015, r.code)
        assertEquals("https://x/pdf-e-fogli.apk", r.apkUrl)
        assertEquals(12781397L, r.size)
        assertEquals("Novità", r.notes)
    }

    @Test fun senzaApkONumeroNonCeAggiornamento() {
        assertNull(UpdateLogic.parseRelease("""{"tag_name":"v1-b5","assets":[]}"""))
        assertNull(UpdateLogic.parseRelease("""{"tag_name":"v1","assets":[{"name":"a.apk","browser_download_url":"u"}]}"""))
        assertNull(UpdateLogic.parseRelease("non è json"))
    }

    @Test fun confrontoVersioni() {
        val r = UpdateLogic.parseRelease(json)
        assertTrue(UpdateLogic.isNewer(r, 1014))
        assertFalse(UpdateLogic.isNewer(r, 1015))
        assertFalse(UpdateLogic.isNewer(null, 1))
    }

    @Test fun leProvaSonoSempreEscluse() {
        val list = """[
          {"tag_name":"v1.5.0-prova-b1100","prerelease":true,"assets":[{"name":"pdf-e-fogli.apk","browser_download_url":"u1"}]},
          {"tag_name":"v1.4.0-prova-b1099","prerelease":false,"assets":[{"name":"pdf-e-fogli.apk","browser_download_url":"u2"}]},
          {"tag_name":"v1.4.0-b1015","prerelease":false,"assets":[{"name":"pdf-e-fogli.apk","browser_download_url":"u3"}]},
          {"tag_name":"v1.3.0-b1014","prerelease":false,"assets":[{"name":"pdf-e-fogli.apk","browser_download_url":"u4"}]},
          {"tag_name":"v9.9.9-b9999","draft":true,"prerelease":false,"assets":[{"name":"pdf-e-fogli.apk","browser_download_url":"u5"}]}
        ]"""
        assertEquals(1015, UpdateLogic.pickBest(list)!!.code)
        assertNull(UpdateLogic.pickBest("[]"))
        assertNull(UpdateLogic.pickBest("""[{"tag_name":"v1.5.0-prova-b1100","prerelease":true,"assets":[{"name":"a.apk","browser_download_url":"u"}]}]"""))
    }
}
