package com.example.blockunknowncalls

import org.json.JSONException
import org.json.JSONObject

/** Versão publicada nos Releases do GitHub. */
data class Release(val version: String, val url: String, val sha256: String) {

    companion object {
        private val TAG = Regex("v(\\d+(?:\\.\\d+){0,2})")
        private val DIGEST = Regex("sha256:([0-9a-f]{64})")

        /** Compara versões "1.2.3" por número: positivo se a > b. "5" e "5.0" são iguais. */
        fun compareVersions(a: String, b: String): Int {
            val pa = a.split('.').map { it.toIntOrNull() ?: 0 }
            val pb = b.split('.').map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(pa.size, pb.size)) {
                val d = (pa.getOrNull(i) ?: 0).compareTo(pb.getOrNull(i) ?: 0)
                if (d != 0) return d
            }
            return 0
        }

        /**
         * Versão nova a partir da resposta de /releases/latest, ou null se não houver:
         * a tag (v5.0) precisa ser maior que a instalada e o release precisa ter o
         * APK com o nome da tag (v5.0.apk) e SHA-256.
         */
        fun newerThan(installed: String, json: String): Release? {
            val release = try { JSONObject(json) } catch (e: JSONException) { return null }
            val tag = release.optString("tag_name")
            val version = TAG.matchEntire(tag)?.groupValues?.get(1) ?: return null
            if (compareVersions(version, installed) <= 0) return null

            val assets = release.optJSONArray("assets") ?: return null
            val apk = (0 until assets.length()).mapNotNull(assets::optJSONObject)
                .firstOrNull { it.optString("name") == "$tag.apk" } ?: return null
            val sha256 = DIGEST.matchEntire(apk.optString("digest"))?.groupValues?.get(1) ?: return null
            val url = apk.optString("browser_download_url").ifEmpty { return null }
            return Release(version, url, sha256)
        }
    }
}
