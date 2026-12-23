package com.example.data.model

data class SavedSearchItem(
    val id: String,
    val label: String,
    val regionCode: String,
    val categoryId: String,
    val channelFilter: ChannelFilterMode,
    val durationFilter: DurationFilterMode,
    val minViewsFilter: MinViewsFilterMode,
    val sortMode: ExploreSortMode,
    val videos: List<ViralVideo>,
    val savedAtMillis: Long,
    val note: String = "",
) {
    val filterSummary: String
        get() = buildList {
            add(ViralRegion.labelForCode(regionCode))
            if (categoryId != "0") add(NicheCategory.labelForId(categoryId))
            if (channelFilter != ChannelFilterMode.ALL) add(channelFilter.label)
            if (durationFilter != DurationFilterMode.ALL) add(durationFilter.label)
            if (minViewsFilter != MinViewsFilterMode.ALL) add(minViewsFilter.label)
        }.joinToString(" • ")
}
