package com.gamut.feature.resolver

import com.gamut.core.common.TextMatch
import com.gamut.core.model.ResolutionMethod
import com.gamut.core.model.ResolvedSource
import com.gamut.core.model.Track
import com.gamut.core.network.YoutubeCandidate
import javax.inject.Inject

class CandidateScorer
    @Inject
    constructor() {
        data class Scored(
            val candidate: YoutubeCandidate,
            val score: Double,
        )

        fun rank(
            candidates: List<YoutubeCandidate>,
            track: Track,
        ): List<Scored> =
            candidates
                .map {
                    Scored(it, score(it, track))
                }.sortedByDescending { it.score }

        companion object {
            const val ACCEPT = 0.60
            const val LOW_CONFIDENCE = 0.45
        }

        fun selectBest(
            candidates: List<YoutubeCandidate>,
            track: Track,
        ): ResolvedSource? {
            val best = rank(candidates, track).firstOrNull()?.takeIf { it.score >= LOW_CONFIDENCE } ?: return null
            val method =
                if (best.candidate.isMusicCatalog ||
                    best.candidate.channelIsTopicChannel
                ) {
                    ResolutionMethod.TOPIC_CHANNEL
                } else {
                    ResolutionMethod.HARD_FILTER
                }
            return ResolvedSource(track.isrc, best.candidate.videoId, method, best.score.toFloat().coerceIn(0f, 1f), 0)
        }

        // How well the words of the title and artist show up in the upload's title and channel.
        // [fuzzy] allows small spelling differences, which romanized text needs ("Chaikovskii" / "Tchaikovsky").
        private fun fit(
            title: Set<String>,
            artist: Set<String>,
            candidateTitle: Set<String>,
            channel: Set<String>,
            exactLength: Boolean,
            fuzzy: Boolean,
        ): Double {
            fun has(
                token: String,
                words: Set<String>,
            ) = if (fuzzy) TextMatch.looseContains(words, token) else token in words

            val coverage = title.count { has(it, candidateTitle) }.toDouble() / title.size.coerceAtLeast(1)
            val artistHit = artist.any { has(it, candidateTitle) || has(it, channel) }
            val junk = (candidateTitle - title - artist).size.coerceAtMost(6)
            // A long, fully matching title at the exact length is strong evidence even when the uploader's name is spelled
            // differently from the catalog's artist. It is still not enough to be cached (see ACCEPT), only to be played.
            val distinctiveExactMatch = exactLength && coverage >= 1.0 && title.size >= 3
            val artistTerm =
                when {
                    artistHit -> 0.25
                    distinctiveExactMatch -> -0.20
                    else -> -0.35
                }
            return 0.55 * coverage + artistTerm - 0.03 * junk
        }

        private fun score(
            candidate: YoutubeCandidate,
            track: Track,
        ): Double {
            val channelName = candidate.channelName.removeSuffix(" - Topic")
            val seconds =
                if (candidate.durationMs > 0L && track.durationMs > 0L) {
                    kotlin.math.abs(candidate.durationMs - track.durationMs) / 1_000
                } else {
                    null
                }
            val exactLength = seconds != null && seconds <= 3

            // Native text, with the full title and with the title minus "(feat. X)" / "- Remastered 2011" decorations.
            val coreText = TextMatch.coreTitle(track.title)
            val titleFull = TextMatch.toks(track.title)
            val titleCore = TextMatch.toks(coreText).ifEmpty { titleFull }
            val artist = TextMatch.toks(track.artist)
            val candidateTitle = TextMatch.toks(candidate.title)
            val channel = TextMatch.toks(channelName)
            var best = fit(titleFull, artist, candidateTitle, channel, exactLength, fuzzy = false)
            if (titleCore != titleFull) best = maxOf(best, fit(titleCore, artist, candidateTitle, channel, exactLength, fuzzy = false))
            val allTitle = (titleFull + titleCore).toMutableSet()
            val allArtist = artist.toMutableSet()
            val allCandidate = candidateTitle.toMutableSet()

            // The same comparison in Latin letters, only when something is written in another script.
            val needsRomanization =
                !(
                    TextMatch.isLatinText(track.title) && TextMatch.isLatinText(track.artist) &&
                        TextMatch.isLatinText(candidate.title) && TextMatch.isLatinText(candidate.channelName)
                )
            if (needsRomanization) {
                val romanFull = TextMatch.romanToks(track.title)
                val romanCore = TextMatch.romanToks(coreText).ifEmpty { romanFull }
                val romanArtist = TextMatch.romanToks(track.artist)
                val romanCandidate = TextMatch.romanToks(candidate.title)
                val romanChannel = TextMatch.romanToks(channelName)
                best = maxOf(best, fit(romanFull, romanArtist, romanCandidate, romanChannel, exactLength, fuzzy = true))
                if (romanCore != romanFull) {
                    best = maxOf(best, fit(romanCore, romanArtist, romanCandidate, romanChannel, exactLength, fuzzy = true))
                }
                allTitle += romanFull + romanCore
                allArtist += romanArtist
                allCandidate += romanCandidate
            }

            var score = best
            if (candidate.channelIsTopicChannel) score += 0.15
            if (candidate.isMusicCatalog) score += 0.10
            // Karaoke, remix and similar markers count against every view, so no view can hide them from the others.
            if (((allCandidate intersect TextMatch.DERIVATIVE) - (allTitle + allArtist)).isNotEmpty()) score -= 0.40
            if (seconds != null) {
                score +=
                    when {
                        seconds <= 3 -> 0.20
                        seconds <= 8 -> 0.05
                        seconds <= 20 -> -0.15
                        // Music videos often add an intro or outro, so a gap of up to 45 seconds is a weaker signal than it was.
                        seconds <= 45 -> -0.30
                        else -> -0.50
                    }
            }
            return score + kotlin.math.ln((candidate.viewCount + 1).toDouble()) / 1_000_000.0
        }
    }
