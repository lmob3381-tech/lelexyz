package com.lelexyz.motion

import com.lelexyz.motion.engine.MotionEvaluator
import com.lelexyz.motion.model.PresetLimits
import com.lelexyz.motion.xml.AlightXmlExporter
import com.lelexyz.motion.xml.AlightXmlParser
import com.lelexyz.motion.xml.SamplePresets
import com.lelexyz.motion.xml.XmlImportResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlightXmlParserTest {

    @Test
    fun parseSamplePreset_succeedsAndPreservesLayers() {
        val sample = SamplePresets.all.first()
        val result = AlightXmlParser.parseBytes(sample.xml.toByteArray(Charsets.UTF_8), sample.title)
        assertTrue(result is XmlImportResult.Success)
        val project = (result as XmlImportResult.Success).project
        assertEquals(3, project.layers.size)
        assertEquals(1080, project.width)
        assertEquals(1920, project.height)

        val roundTrip = AlightXmlExporter.exportToXml(project)
        assertTrue(roundTrip.size <= PresetLimits.MAX_PRESET_BYTES)
    }

    @Test
    fun parseBytes_rejectsPresetLargerThan5MB() {
        val oversized = ByteArray((PresetLimits.MAX_PRESET_BYTES + 1024).toInt()) { 'a'.code.toByte() }
        val result = AlightXmlParser.parseBytes(oversized)
        assertTrue(result is XmlImportResult.Error)
    }

    @Test
    fun evaluateLayer_interpolatesParentChildTransform() {
        val sample = SamplePresets.all.first()
        val project = (AlightXmlParser.parseBytes(sample.xml.toByteArray()) as XmlImportResult.Success).project
        val cardLayer = project.layers.first { it.id == "card_bg" }
        val trMid = MotionEvaluator.evaluateLayer(cardLayer, project, 500L)
        assertTrue(trMid.scaleX > 1.0f)
    }
}
