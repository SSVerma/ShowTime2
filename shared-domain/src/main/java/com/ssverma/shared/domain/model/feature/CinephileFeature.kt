package com.ssverma.shared.domain.model.feature

enum class CinephileFeature(
    val id: String,
    val isBadgeEligible: Boolean = true
) {
    MY_LISTS("hub_my_lists", isBadgeEligible = false),
    COMMUNITY_LISTS("hub_community_lists", isBadgeEligible = true),
    CINEMA_DIARY("hub_cinema_diary", isBadgeEligible = true),
    DAILY_GAME("hub_daily_game", isBadgeEligible = true),
    DAILY_POLL("hub_daily_poll", isBadgeEligible = true),
    MOVIE_MATCH("hub_movie_match", isBadgeEligible = true),
    TASTE_PROFILE("hub_taste_profile", isBadgeEligible = true),
    BACKLOG_CHALLENGES("hub_challenges", isBadgeEligible = true),
    CINEMA_RECEIPT("hub_receipt", isBadgeEligible = true),
    PEOPLE("hub_people", isBadgeEligible = false),
    DISCOVERY("hub_discovery", isBadgeEligible = true),
    HOME_SCREEN_WIDGETS("hub_widgets", isBadgeEligible = true),
    CUSTOM_POSTERS("hub_custom_posters", isBadgeEligible = true),
    FOUR_FAVORITES("hub_four_favorites", isBadgeEligible = true),
    EPISODE_HEATMAP("hub_episode_heatmap", isBadgeEligible = true),
    FILMOGRAPHY_TRACKER("hub_filmography_tracker", isBadgeEligible = true),
    LIBRARY_IMPORTER("hub_library_importer", isBadgeEligible = true),
    RELEASE_CALENDAR("hub_release_calendar", isBadgeEligible = true),
    POST_CREDITS_SCENE("hub_post_credits_scene", isBadgeEligible = true),
    AVAILABILITY_FLIPS("hub_availability_flips", isBadgeEligible = true);

    fun isNew(acknowledgedFeatures: Set<String>): Boolean {
        return isBadgeEligible && id !in acknowledgedFeatures
    }
}
