package me.starford.fluxmusic
import org.junit.Assert.assertEquals
import org.junit.Test
class FmtTest { @Test fun fmtWorks() { assertEquals("3:05", fmt(185_000)); assertEquals("0:00", fmt(0)) } }
