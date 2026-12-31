package com.sotnikovasex.footballmanager.storage

import com.sotnikovasex.footballmanager.domain.FootballWorld
import com.sotnikovasex.footballmanager.domain.RegionalRatingSnapshot
import com.sotnikovasex.footballmanager.domain.WorldRegion

interface WorldCatalogStore {
    fun saveFootballWorld(world: FootballWorld)

    fun loadFootballWorld(): FootballWorld?

    fun saveRegionalRatingSnapshot(snapshot: RegionalRatingSnapshot)

    fun loadRegionalRatingSnapshot(
        region: WorldRegion,
        asOfYear: Int,
        rulesVersion: String
    ): RegionalRatingSnapshot?
}
