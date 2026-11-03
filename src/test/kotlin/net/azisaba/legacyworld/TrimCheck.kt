package net.azisaba.legacyworld

import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import net.azisaba.legacyworld.trim.CaveTrimPack
import java.io.File
import java.util.logging.Logger

/** バニラの overworld.json に洞窟除去を適用して final_density を表示する: TrimCheck <overworld.json> */
fun main(args: Array<String>) {
    val settings = JsonParser.parseString(File(args[0]).readText()).asJsonObject
    val ok = CaveTrimPack.trim(settings, Logger.getLogger("check"))
    println("trim ok = $ok")
    println(GsonBuilder().setPrettyPrinting().create().toJson(settings.getAsJsonObject("noise_router").get("final_density")))
}
