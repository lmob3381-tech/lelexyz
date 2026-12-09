package com.lelexyz.motion.xml

data class SamplePreset(
    val title: String,
    val subtitle: String,
    val xml: String
)

object SamplePresets {

    val all = listOf(
        SamplePreset(
            title = "Jedag-Jedug Beat Shake",
            subtitle = "Null parent + Pulse + Swing XML Preset (9:16)",
            xml = """
                <?xml version="1.0" encoding="utf-8"?>
                <scene title="Jedag-Jedug Beat Shake" width="1080" height="1920" fps="30" totalTime="4000" bgcolor="#FF0E0F14">
                  <nullobj id="cam_null" label="Beat Camera Null" startTime="0" endTime="4000">
                    <transform>
                      <location>
                        <kf t="0" v="540,960" e="linear" />
                        <kf t="500" v="540,920" e="cubicBezier(0.22,1.28,0.36,1.0)" />
                        <kf t="1000" v="540,960" e="easeOut" />
                        <kf t="1500" v="540,920" e="cubicBezier(0.22,1.28,0.36,1.0)" />
                        <kf t="2000" v="540,960" e="easeOut" />
                      </location>
                      <scale>
                        <kf t="0" v="1.0,1.0" e="linear" />
                        <kf t="450" v="1.18,1.18" e="cubicBezier(0.16,1.0,0.3,1.0)" />
                        <kf t="900" v="1.0,1.0" e="easeOut" />
                        <kf t="1450" v="1.18,1.18" e="cubicBezier(0.16,1.0,0.3,1.0)" />
                        <kf t="1900" v="1.0,1.0" e="easeOut" />
                      </scale>
                    </transform>
                    <effect id="swing" intensity="0.22" frequency="2.0" />
                  </nullobj>
                  <shape id="card_bg" parent="cam_null" label="Neon Card" startTime="0" endTime="4000" width="680" height="680" cornerRadius="64" fillColor="#FF6C5CE7" strokeColor="#FF00E5A3" strokeWidth="10" s="roundrect">
                    <transform>
                      <location><kf t="0" v="540,960" e="linear" /></location>
                      <rotation>
                        <kf t="0" v="-6" e="easeInOut" />
                        <kf t="2000" v="6" e="easeInOut" />
                        <kf t="4000" v="-6" e="easeInOut" />
                      </rotation>
                    </transform>
                    <effect id="drop_shadow" intensity="0.65" frequency="1.0" />
                  </shape>
                  <text id="headline" parent="cam_null" label="Beat Title" startTime="0" endTime="4000" fillColor="#FFFFFFFF" text="LELE MOTION" size="86">
                    <transform>
                      <location><kf t="0" v="540,960" e="linear" /></location>
                    </transform>
                    <effect id="pulse" intensity="0.45" frequency="2.0" />
                  </text>
                </scene>
            """.trimIndent()
        ),
        SamplePreset(
            title = "Smooth Kinetic Typography",
            subtitle = "EaseInOut + Oscillate + Blur Entrance",
            xml = """
                <?xml version="1.0" encoding="utf-8"?>
                <scene title="Smooth Kinetic Typography" width="1080" height="1920" fps="30" totalTime="4500" bgcolor="#FF10131C">
                  <shape id="orb" label="Accent Orb" startTime="0" endTime="4500" width="420" height="420" cornerRadius="210" fillColor="#4400E5A3" strokeColor="#FF00E5A3" strokeWidth="4" s="circle">
                    <transform>
                      <location>
                        <kf t="0" v="540,1200" e="linear" />
                        <kf t="1200" v="540,960" e="cubicBezier(0.22,1.0,0.36,1.0)" />
                      </location>
                      <scale>
                        <kf t="0" v="0.4,0.4" e="linear" />
                        <kf t="1200" v="1.2,1.2" e="easeOut" />
                      </scale>
                    </transform>
                    <effect id="oscillate" intensity="0.35" frequency="1.2" />
                  </shape>
                  <text id="title_txt" label="Main Title" startTime="200" endTime="4500" fillColor="#FF00E5A3" text="CRAFTED FAST" size="84">
                    <transform>
                      <location>
                        <kf t="200" v="540,1120" e="linear" />
                        <kf t="1100" v="540,940" e="cubicBezier(0.16,1.0,0.3,1.0)" />
                      </location>
                      <opacity>
                        <kf t="200" v="0.0" e="linear" />
                        <kf t="900" v="1.0" e="easeOut" />
                      </opacity>
                    </transform>
                  </text>
                  <text id="sub_txt" label="Subtitle" startTime="600" endTime="4500" fillColor="#FFB8C2CC" text="Lightweight XML Engine" size="46">
                    <transform>
                      <location>
                        <kf t="600" v="540,1040" e="linear" />
                        <kf t="1400" v="540,1025" e="easeOut" />
                      </location>
                      <opacity>
                        <kf t="600" v="0.0" e="linear" />
                        <kf t="1300" v="1.0" e="easeOut" />
                      </opacity>
                    </transform>
                  </text>
                </scene>
            """.trimIndent()
        ),
        SamplePreset(
            title = "Neon Star Spinner",
            subtitle = "Multi-keyframe Rotation + Hue Shift",
            xml = """
                <?xml version="1.0" encoding="utf-8"?>
                <scene title="Neon Star Spinner" width="1080" height="1920" fps="30" totalTime="3500" bgcolor="#FF0B0D13">
                  <shape id="star_main" label="Spinning Star" startTime="0" endTime="3500" width="460" height="460" cornerRadius="0" fillColor="#FFFFC312" strokeColor="#FFFFFFFF" strokeWidth="8" s="star">
                    <transform>
                      <location><kf t="0" v="540,960" e="linear" /></location>
                      <rotation>
                        <kf t="0" v="0" e="linear" />
                        <kf t="3500" v="360" e="easeInOut" />
                      </rotation>
                      <scale>
                        <kf t="0" v="0.8,0.8" e="linear" />
                        <kf t="1750" v="1.25,1.25" e="easeInOut" />
                        <kf t="3500" v="0.8,0.8" e="easeInOut" />
                      </scale>
                    </transform>
                    <effect id="drop_shadow" intensity="0.7" frequency="1.0" />
                  </shape>
                </scene>
            """.trimIndent()
        )
    )
}
