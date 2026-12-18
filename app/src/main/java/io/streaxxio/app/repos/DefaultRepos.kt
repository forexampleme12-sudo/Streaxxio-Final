package io.streaxxio.app.repos

object DefaultRepos {
    data class Entry(val name: String, val url: String)

    val all: List<Entry> = listOf(
        Entry(
            "CloudStream Official",
            "https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json"
        ),
        Entry(
            "Phisher Repo",
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/repo.json"
        ),
        Entry(
            "Raghav Repo",
            "https://raw.githubusercontent.com/KSHITIJ8473/raghav/builds/repo.json"
        ),
        Entry(
            "Indflix",
            "https://raw.githubusercontent.com/dipender98/Indflix/builds/repo.json"
        ),
        Entry(
            "FLUMMOX Repo",
            "https://raw.githubusercontent.com/FlummoxGamer/FLUMMOX-Repo/builds/repo.json"
        ),
        Entry(
            "CSX Repo",
            "https://raw.githubusercontent.com/SaurabhKaperwan/CSX/builds/CS.json"
        ),
        Entry(
            "doGior's Had Enough",
            "https://raw.githubusercontent.com/doGior/doGiorsHadEnough/builds/repo.json"
        ),
        Entry(
            "Hungrysturdy",
            "https://raw.githubusercontent.com/techmind09/hungrysturdy/main/repo.json"
        ),
    )
}
