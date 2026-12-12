package com.gamut.feature.resolver.tagging

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class Mp4TagWriterTest {
    private val created = mutableListOf<File>()

    @After
    fun cleanUp() {
        created.forEach {
            it.delete()
            File(it.path + ".tagged").delete()
        }
    }

    private fun box(
        type: String,
        payload: ByteArray = ByteArray(0),
    ): ByteArray =
        ByteBuffer
            .allocate(8 + payload.size)
            .putInt(8 + payload.size)
            .put(type.toByteArray(Charsets.ISO_8859_1))
            .put(payload)
            .array()

    private fun u32(v: Long): ByteArray = ByteBuffer.allocate(4).putInt(v.toInt()).array()

    private fun u64(v: Long): ByteArray = ByteBuffer.allocate(8).putLong(v).array()

    private fun moov(
        chunkOffset: Long,
        wide: Boolean,
        udtaChildren: ByteArray?,
    ): ByteArray {
        val table = if (wide) box("co64", u32(0) + u32(1) + u64(chunkOffset)) else box("stco", u32(0) + u32(1) + u32(chunkOffset))
        val trak = box("trak", box("mdia", box("minf", box("stbl", table))))
        val udta = udtaChildren?.let { box("udta", it) } ?: ByteArray(0)
        return box("moov", box("mvhd", ByteArray(100)) + trak + udta)
    }

    private class Built(
        val bytes: ByteArray,
        val audioStart: Long,
        val audio: ByteArray,
    )

    private fun build(
        moovFirst: Boolean,
        wide: Boolean = false,
        udtaChildren: ByteArray? = null,
        chunkOffsetOverride: Long? = null,
    ): Built {
        val ftyp = box("ftyp", "isom".toByteArray() + u32(0) + "isom".toByteArray())
        val audio = ByteArray(64) { (it + 1).toByte() }
        val mdat = box("mdat", audio)
        val moovSize = moov(0, wide, udtaChildren).size
        val audioStart = if (moovFirst) ftyp.size + moovSize + 8 else ftyp.size + 8
        val moov = moov(chunkOffsetOverride ?: audioStart.toLong(), wide, udtaChildren)
        val bytes = if (moovFirst) ftyp + moov + mdat else ftyp + mdat + moov
        return Built(bytes, audioStart.toLong(), audio)
    }

    private fun fileOf(bytes: ByteArray): File = File.createTempFile("mp4tag", ".m4a").also {
        it.writeBytes(bytes)
        created += it
    }

    private fun indexOf(
        haystack: ByteArray,
        needle: ByteArray,
        from: Int = 0,
    ): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in from..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    private fun contains(
        haystack: ByteArray,
        text: String,
    ) = indexOf(haystack, text.toByteArray(Charsets.UTF_8)) >= 0

    private fun countOf(
        haystack: ByteArray,
        text: String,
    ): Int {
        val needle = text.toByteArray(Charsets.ISO_8859_1)
        var count = 0
        var at = indexOf(haystack, needle)
        while (at >= 0) {
            count++
            at = indexOf(haystack, needle, at + 1)
        }
        return count
    }

    private fun firstChunkOffset(
        bytes: ByteArray,
        wide: Boolean,
    ): Long {
        val at = indexOf(bytes, (if (wide) "co64" else "stco").toByteArray(Charsets.ISO_8859_1))
        val bb = ByteBuffer.wrap(bytes)
        return if (wide) bb.getLong(at + 12) else bb.getInt(at + 12).toLong() and 0xFFFFFFFFL
    }

    private fun assertAudioAt(
        out: ByteArray,
        offset: Long,
        expected: ByteArray,
    ) = assertArrayEquals(expected, out.copyOfRange(offset.toInt(), offset.toInt() + expected.size))

    private val tags = AudioTags(title = "Blinding Lights", artist = "The Weeknd", album = "Caf\u00E9 Del Mar", isrc = "USUG11904206")

    @Test
    fun writesTagsAndKeepsChunkOffsetsPointingAtTheSameAudio() {
        val built = build(moovFirst = true)
        val file = fileOf(built.bytes)

        assertTrue(Mp4TagWriter.write(file, tags))

        val out = file.readBytes()
        assertEquals("ftyp", String(out, 4, 4, Charsets.ISO_8859_1))
        listOf("Blinding Lights", "The Weeknd", "Caf\u00E9 Del Mar", "USUG11904206").forEach { assertTrue(it, contains(out, it)) }
        assertTrue("metadata makes the file bigger", out.size > built.bytes.size)
        val offset = firstChunkOffset(out, wide = false)
        assertTrue("moov grew, so the audio moved", offset > built.audioStart)
        assertAudioAt(out, offset, built.audio)
        assertFalse(File(file.path + ".tagged").exists())
    }

    @Test
    fun whenMoovComesAfterTheAudioNothingIsShifted() {
        val built = build(moovFirst = false)
        val file = fileOf(built.bytes)

        assertTrue(Mp4TagWriter.write(file, tags))

        val out = file.readBytes()
        assertEquals(built.audioStart, firstChunkOffset(out, wide = false))
        assertAudioAt(out, built.audioStart, built.audio)
    }

    @Test
    fun sixtyFourBitChunkOffsetsAreShiftedToo() {
        val built = build(moovFirst = true, wide = true)
        val file = fileOf(built.bytes)

        assertTrue(Mp4TagWriter.write(file, tags))

        val out = file.readBytes()
        val offset = firstChunkOffset(out, wide = true)
        assertTrue(offset > built.audioStart)
        assertAudioAt(out, offset, built.audio)
    }

    @Test
    fun taggingTwiceReplacesTheOldTagsAndKeepsOtherMetadata() {
        val built = build(moovFirst = true, udtaChildren = box("name", "keepme".toByteArray()))
        val file = fileOf(built.bytes)

        assertTrue(Mp4TagWriter.write(file, AudioTags(title = "First Title", artist = "A")))
        assertTrue(Mp4TagWriter.write(file, AudioTags(title = "Second Title", artist = "A")))

        val out = file.readBytes()
        assertTrue(contains(out, "Second Title"))
        assertFalse(contains(out, "First Title"))
        assertTrue("unrelated udta children survive", contains(out, "keepme"))
        assertEquals("exactly one tag list", 1, countOf(out, "ilst"))
        assertAudioAt(out, firstChunkOffset(out, wide = false), built.audio)
    }

    @Test
    fun coverArtFormatFollowsTheMimeType() {
        fun coverFlags(mime: String): Long {
            val file = fileOf(build(moovFirst = true).bytes)
            assertTrue(Mp4TagWriter.write(file, AudioTags(title = "t", artist = "a", cover = byteArrayOf(1, 2, 3), coverMime = mime)))
            val out = file.readBytes()
            val covr = indexOf(out, "covr".toByteArray(Charsets.ISO_8859_1))
            return ByteBuffer.wrap(out).getInt(covr + 12).toLong()
        }

        assertEquals(14L, coverFlags("image/png"))
        assertEquals(13L, coverFlags("image/jpeg"))
    }

    @Test
    fun blankValuesAreSkippedButTheFileStaysValid() {
        val built = build(moovFirst = true)
        val file = fileOf(built.bytes)

        assertTrue(Mp4TagWriter.write(file, AudioTags(title = "", artist = "   ")))

        val out = file.readBytes()
        assertEquals(-1, indexOf(out, "\u00A9nam".toByteArray(Charsets.ISO_8859_1)))
        assertAudioAt(out, firstChunkOffset(out, wide = false), built.audio)
    }

    @Test
    fun aFragmentedFileIsTaggedAndItsRandomAccessIndexIsDropped() {
        val ftyp = box("ftyp", "iso5".toByteArray() + u32(0) + "iso5".toByteArray())
        val tfhd = box("tfhd", u32(0x020000) + u32(1))
        val moof = box("moof", box("traf", tfhd))
        val bytes = ftyp + moov(0, wide = false, udtaChildren = null) + moof + box("mdat", ByteArray(32)) + box("mfra", ByteArray(8))
        val file = fileOf(bytes)

        assertTrue(Mp4TagWriter.write(file, tags))

        val out = file.readBytes()
        assertTrue(contains(out, "Blinding Lights"))
        assertTrue(contains(out, "moof"))
        assertTrue(contains(out, "mdat"))
        assertFalse("stale mfra offsets must not be kept", contains(out, "mfra"))
    }

    private fun assertRejectedAndUntouched(bytes: ByteArray) {
        val file = fileOf(bytes)

        assertFalse(Mp4TagWriter.write(file, tags))

        assertArrayEquals("the original file must be untouched", bytes, file.readBytes())
        assertFalse("no half-written temp file left behind", File(file.path + ".tagged").exists())
    }

    @Test
    fun aFileWithoutMoovIsRejected() {
        val ftyp = box("ftyp", "isom".toByteArray() + u32(0) + "isom".toByteArray())
        assertRejectedAndUntouched(ftyp + box("mdat", ByteArray(64)))
    }

    @Test
    fun aTruncatedFileIsRejected() {
        val built = build(moovFirst = true)
        assertRejectedAndUntouched(built.bytes.copyOf(built.bytes.size - 10))
    }

    @Test
    fun garbageAndEmptyFilesAreRejected() {
        assertRejectedAndUntouched(ByteArray(5) { 7 })
        assertRejectedAndUntouched(ByteArray(0))
    }

    @Test
    fun aFileWhoseChunkOffsetsAreAlreadyBrokenIsRejectedAfterTheTempFileWasWritten() {
        assertRejectedAndUntouched(build(moovFirst = true, chunkOffsetOverride = 5L).bytes)
    }

    @Test
    fun aFragmentedFileWithASegmentIndexBeforeMoovIsRejected() {
        val ftyp = box("ftyp", "iso5".toByteArray() + u32(0) + "iso5".toByteArray())
        assertRejectedAndUntouched(ftyp + box("sidx", ByteArray(12)) + moov(0, wide = false, udtaChildren = null) + box("moof"))
    }

    @Test
    fun aFragmentedFileWithAbsoluteBaseOffsetsIsRejected() {
        val ftyp = box("ftyp", "iso5".toByteArray() + u32(0) + "iso5".toByteArray())
        val tfhd = box("tfhd", u32(0x000001) + u32(1))
        val moof = box("moof", box("traf", tfhd))
        assertRejectedAndUntouched(ftyp + moov(0, wide = false, udtaChildren = null) + moof + box("mdat", ByteArray(32)))
    }
}
