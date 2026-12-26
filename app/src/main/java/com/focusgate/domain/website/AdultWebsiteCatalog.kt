package com.focusgate.domain.website

import java.util.Locale

/**
 * 100% offline, privacy-preserving adult and pornographic website catalog.
 *
 * FocusGate never sends visited URLs over the network (it does not even request the
 * `INTERNET` permission). Adult website detection therefore relies on a curated
 * local domain catalog, adult top-level domains, and unambiguous explicit host/path
 * tokens with safeguards against false positives (the Scunthorpe problem).
 */
object AdultWebsiteCatalog {

    private val ADULT_TLDS: Set<String> = setOf(
        ".xxx",
        ".porn",
        ".sex",
        ".adult",
    )

    private val ADULT_DOMAINS: Set<String> = setOf(
        // Major tube / video platforms and mirrors
        "pornhub.com",
        "pornhub.org",
        "pornhubpremium.com",
        "xvideos.com",
        "xvideos2.com",
        "xvideos.es",
        "xnxx.com",
        "xnxx2.com",
        "xnxx.tv",
        "xhamster.com",
        "xhamster2.com",
        "xhamster3.com",
        "xhamster42.com",
        "xhamsterlive.com",
        "redtube.com",
        "redtube.net",
        "youporn.com",
        "youporn.tv",
        "spankbang.com",
        "eporner.com",
        "tube8.com",
        "beeg.com",
        "youjizz.com",
        "tnaflix.com",
        "drtuber.com",
        "sunporno.com",
        "porntrex.com",
        "hqporner.com",
        "ixxx.com",
        "fuq.com",
        "porn.com",
        "txxx.com",
        "upornia.com",
        "daftsex.com",
        "sxyprn.com",
        "yespornplease.com",
        "watchporn.to",
        "porndoe.com",
        "pornone.com",
        "pornhat.com",
        "porn300.com",
        "porngo.com",
        "porntube.com",
        "pornmd.com",
        "pornzog.com",
        "thumbzilla.com",
        "extremetube.com",
        "keezmovies.com",
        "spankwire.com",
        "slutload.com",
        "empflix.com",
        "nuvid.com",
        "alohatube.com",
        "4tube.com",
        "fux.com",
        "pornerbros.com",
        "hclips.com",
        "hdzog.com",
        "tubepornclassic.com",
        "vporn.com",
        "anysex.com",
        "gotporn.com",
        "ah-me.com",
        "motherless.com",
        "heavy-r.com",
        "efukt.com",
        "sex.com",
        "ok.xxx",
        "fapster.xxx",
        "erome.com",
        "redgifs.com",
        "scrolller.com",
        "literotica.com",

        // JAV / Asian adult video
        "vjav.com",
        "javhd.com",
        "javmost.com",
        "missav.com",
        "jable.tv",
        "thisav.com",
        "javlibrary.com",
        "javbus.com",
        "1pondo.tv",
        "caribbeancom.com",
        "tokyo-hot.com",
        "dmm.co.jp",

        // Hentai / animated / booru
        "nhentai.net",
        "hanime.tv",
        "hentaihaven.xxx",
        "rule34.xxx",
        "e-hentai.org",
        "exhentai.org",
        "gelbooru.com",
        "danbooru.donmai.us",
        "sankakucomplex.com",
        "fakku.net",
        "hitomi.la",
        "tsumino.com",
        "zzcartoon.com",
        "multporn.net",
        "luscious.net",
        "8muses.com",
        "hentaifox.com",
        "hentai2read.com",
        "simply-hentai.com",
        "pururin.to",
        "asmhentai.com",
        "imhentai.xxx",
        "hentai.tv",

        // Live cams
        "chaturbate.com",
        "chaturbate.eu",
        "stripchat.com",
        "stripchat.global",
        "bongacams.com",
        "livejasmin.com",
        "myfreecams.com",
        "cam4.com",
        "camsoda.com",
        "flirt4free.com",
        "imlive.com",
        "streamate.com",
        "cams.com",
        "jerkmate.com",
        "xcams.com",
        "camwhores.tv",

        // Studios & networks
        "brazzers.com",
        "bangbros.com",
        "realitykings.com",
        "naughtyamerica.com",
        "mofos.com",
        "digitalplayground.com",
        "evilangel.com",
        "blacked.com",
        "tushy.com",
        "vixen.com",
        "deeper.com",
        "kink.com",
        "teamskeet.com",
        "mylf.com",
        "twistys.com",
        "babes.com",
        "adulttime.com",
        "wicked.com",
        "vivid.com",
        "penthouse.com",
        "playboy.com",
        "hustler.com",
        "scoreland.com",
        "julesjordan.com",
        "fakehub.com",
        "nubiles.net",
        "metart.com",
        "femjoy.com",
        "hegre.com",
        "joymii.com",

        // Creator / leak / adult social & dating
        "onlyfans.com",
        "fansly.com",
        "manyvids.com",
        "clips4sale.com",
        "iwantclips.com",
        "loyalfans.com",
        "justfor.fans",
        "fapello.com",
        "coomer.su",
        "kemono.su",
        "fetlife.com",
        "adultfriendfinder.com",
        "ashleymadison.com",
        "bdsmlr.com",
        "newtumbl.com",
    )

    /**
     * Unambiguous explicit substrings in a domain host.
     *
     * Avoids short ambiguous substrings like `"sex"` or `"ass"` so legitimate domains
     * (`essex.ac.uk`, `sussex.ac.uk`, `classic.com`, `therapist.com`) never trigger.
     */
    private val ADULT_HOST_TOKENS: Set<String> = setOf(
        "porn",
        "xxx",
        "hentai",
        "xvideos",
        "xnxx",
        "xhamster",
        "redtube",
        "youporn",
        "brazzers",
        "chaturbate",
        "onlyfans",
        "fansly",
        "spankbang",
        "eporner",
        "rule34",
        "nhentai",
        "stripchat",
        "bongacams",
        "livejasmin",
        "myfreecams",
        "camsoda",
        "fapello",
        "javhd",
        "motherless",
        "manyvids",
        "nsfw",
        "erotica",
        "camgirl",
        "sexvideo",
        "sexcam",
        "pornvideos",
        "adultvideo",
        "tube8",
        "youjizz",
        "tnaflix",
        "drtuber",
        "redgifs",
        "erome",
    )

    /** Unambiguous explicit tokens checked as whole segments in the URL path/query. */
    private val ADULT_PATH_TOKENS: Set<String> = setOf(
        "porn",
        "pornhub",
        "xvideos",
        "xnxx",
        "xhamster",
        "hentai",
        "nsfw",
        "redtube",
        "youporn",
        "brazzers",
        "chaturbate",
        "rule34",
        "nhentai",
        "xxx",
    )

    private val PATH_TOKEN_SPLIT = Regex("[^a-z0-9]+")

    val domainCount: Int get() = ADULT_DOMAINS.size

    /**
     * Returns true when [url] or its normalized [host] matches an adult TLD, known adult
     * domain, explicit host token, or explicit path/query token.
     */
    fun isAdult(url: String, host: String): Boolean {
        if (host.isEmpty()) return false
        if (ADULT_TLDS.any { host.endsWith(it) }) return true
        if (ADULT_DOMAINS.any { WebsiteUrlNormalizer.matchesDomain(host, it) }) return true
        if (ADULT_HOST_TOKENS.any { token -> host.contains(token) }) return true

        val trimmed = url.trim().lowercase(Locale.ROOT)
        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
        val sepIndex = withoutScheme.indexOfAny(charArrayOf('/', '?'))
        if (sepIndex >= 0) {
            val pathAndQuery = withoutScheme.substring(sepIndex + 1)
            val segments = pathAndQuery.split(PATH_TOKEN_SPLIT)
            if (segments.any { it in ADULT_PATH_TOKENS }) return true
        }
        return false
    }
}
