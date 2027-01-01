package app.talktofit.exerciseplayer.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Food diary inspired by Fud AI (github.com/apoorvdarshan/fud-ai, MIT):
 * say it, snap it, or type it — check the numbers, then they go in your diary.
 * Written for ChargeFit; AI estimates use the user's own Gemini API key.
 */
data class FoodEntry(
    val name: String,
    val meal: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
)

data class FoodDay(val entries: List<FoodEntry> = emptyList(), val waterMl: Int = 0) {
    val kcal: Double get() = entries.sumOf { it.kcal }
    val protein: Double get() = entries.sumOf { it.protein }
    val carbs: Double get() = entries.sumOf { it.carbs }
    val fat: Double get() = entries.sumOf { it.fat }
}

class FoodStore(context: Context) {
    private val prefs = context.getSharedPreferences("food_diary", Context.MODE_PRIVATE)

    fun load(): Map<String, FoodDay> {
        val raw = prefs.getString("days", null) ?: return emptyMap()
        return parse(raw)
    }

    fun parse(raw: String): Map<String, FoodDay> = try {
        val json = JSONObject(raw)
        buildMap {
            for (date in json.keys()) {
                val day = json.getJSONObject(date)
                val array = day.optJSONArray("entries") ?: JSONArray()
                val entries = List(array.length()) { i ->
                    val e = array.getJSONObject(i)
                    FoodEntry(
                        e.optString("name"), e.optString("meal", "Snack"),
                        e.optDouble("kcal"), e.optDouble("protein"),
                        e.optDouble("carbs"), e.optDouble("fat"),
                    )
                }
                put(date, FoodDay(entries, day.optInt("waterMl")))
            }
        }
    } catch (e: Exception) {
        emptyMap()
    }

    fun toJson(days: Map<String, FoodDay>): String {
        val json = JSONObject()
        for ((date, day) in days.toSortedMap()) {
            if (day.entries.isEmpty() && day.waterMl == 0) continue
            val array = JSONArray()
            for (e in day.entries) {
                array.put(
                    JSONObject().put("name", e.name).put("meal", e.meal)
                        .put("kcal", e.kcal).put("protein", e.protein)
                        .put("carbs", e.carbs).put("fat", e.fat)
                )
            }
            json.put(date, JSONObject().put("entries", array).put("waterMl", day.waterMl))
        }
        return json.toString()
    }

    fun save(days: Map<String, FoodDay>) {
        prefs.edit().putString("days", toJson(days)).apply()
    }
}

/** Built-in foods, per serving: name, serving, kcal, protein, carbs, fat. */
data class KnownFood(
    val name: String, val serving: String,
    val kcal: Double, val protein: Double, val carbs: Double, val fat: Double,
)

val KnownFoods = listOf(
    KnownFood("Roti / Chapati", "1 piece", 104.0, 3.0, 18.0, 3.0),
    KnownFood("Paratha", "1 piece", 260.0, 5.0, 36.0, 10.0),
    KnownFood("White rice, cooked", "1 cup", 205.0, 4.0, 45.0, 0.5),
    KnownFood("Brown rice, cooked", "1 cup", 215.0, 5.0, 45.0, 2.0),
    KnownFood("Dal (cooked)", "1 cup", 230.0, 14.0, 32.0, 6.0),
    KnownFood("Rajma curry", "1 cup", 260.0, 13.0, 36.0, 7.0),
    KnownFood("Chole", "1 cup", 270.0, 12.0, 38.0, 8.0),
    KnownFood("Paneer", "100 g", 265.0, 18.0, 4.0, 20.0),
    KnownFood("Paneer butter masala", "1 cup", 360.0, 14.0, 14.0, 28.0),
    KnownFood("Chicken curry", "1 cup", 320.0, 28.0, 10.0, 18.0),
    KnownFood("Chicken breast, grilled", "100 g", 165.0, 31.0, 0.0, 4.0),
    KnownFood("Egg, boiled", "1 egg", 78.0, 6.0, 1.0, 5.0),
    KnownFood("Omelette (2 eggs)", "1 serving", 190.0, 13.0, 2.0, 14.0),
    KnownFood("Milk, whole", "250 ml", 150.0, 8.0, 12.0, 8.0),
    KnownFood("Curd / Yogurt", "1 cup", 150.0, 9.0, 12.0, 7.0),
    KnownFood("Greek yogurt", "170 g", 100.0, 17.0, 6.0, 1.0),
    KnownFood("Whey protein shake", "1 scoop", 120.0, 24.0, 3.0, 1.0),
    KnownFood("Idli", "2 pieces", 140.0, 4.0, 28.0, 1.0),
    KnownFood("Dosa, plain", "1 piece", 170.0, 4.0, 30.0, 4.0),
    KnownFood("Masala dosa", "1 piece", 280.0, 6.0, 42.0, 9.0),
    KnownFood("Poha", "1 cup", 250.0, 5.0, 42.0, 7.0),
    KnownFood("Upma", "1 cup", 260.0, 6.0, 40.0, 8.0),
    KnownFood("Samosa", "1 piece", 260.0, 4.0, 30.0, 13.0),
    KnownFood("Aloo paratha + curd", "1 serving", 420.0, 10.0, 58.0, 16.0),
    KnownFood("Biryani, chicken", "1 plate", 650.0, 32.0, 72.0, 24.0),
    KnownFood("Biryani, veg", "1 plate", 550.0, 12.0, 78.0, 20.0),
    KnownFood("Khichdi", "1 cup", 320.0, 10.0, 52.0, 7.0),
    KnownFood("Sabzi (mixed veg)", "1 cup", 160.0, 5.0, 18.0, 7.0),
    KnownFood("Palak paneer", "1 cup", 300.0, 15.0, 10.0, 22.0),
    KnownFood("Butter chicken", "1 cup", 440.0, 28.0, 12.0, 31.0),
    KnownFood("Fish curry", "1 cup", 290.0, 26.0, 9.0, 16.0),
    KnownFood("Banana", "1 medium", 105.0, 1.0, 27.0, 0.5),
    KnownFood("Apple", "1 medium", 95.0, 0.5, 25.0, 0.5),
    KnownFood("Mango", "1 cup", 100.0, 1.0, 25.0, 0.5),
    KnownFood("Peanut butter", "2 tbsp", 190.0, 8.0, 6.0, 16.0),
    KnownFood("Almonds", "28 g", 165.0, 6.0, 6.0, 14.0),
    KnownFood("Peanuts", "28 g", 160.0, 7.0, 5.0, 14.0),
    KnownFood("Oats, cooked", "1 cup", 150.0, 5.0, 27.0, 3.0),
    KnownFood("Bread, white", "1 slice", 80.0, 3.0, 14.0, 1.0),
    KnownFood("Bread, whole wheat", "1 slice", 80.0, 4.0, 14.0, 1.0),
    KnownFood("Cheese slice", "1 slice", 60.0, 4.0, 1.0, 5.0),
    KnownFood("Butter", "1 tbsp", 100.0, 0.0, 0.0, 11.0),
    KnownFood("Ghee", "1 tbsp", 120.0, 0.0, 0.0, 14.0),
    KnownFood("Sugar", "1 tsp", 16.0, 0.0, 4.0, 0.0),
    KnownFood("Chai with milk + sugar", "1 cup", 90.0, 3.0, 13.0, 3.0),
    KnownFood("Coffee with milk", "1 cup", 60.0, 3.0, 6.0, 3.0),
    KnownFood("Latte", "250 ml", 120.0, 6.0, 10.0, 6.0),
    KnownFood("Orange juice", "250 ml", 110.0, 2.0, 26.0, 0.5),
    KnownFood("Cola", "330 ml", 140.0, 0.0, 39.0, 0.0),
    KnownFood("Pizza slice", "1 slice", 285.0, 12.0, 36.0, 10.0),
    KnownFood("Burger, veg", "1 piece", 420.0, 12.0, 48.0, 19.0),
    KnownFood("Burger, chicken", "1 piece", 480.0, 24.0, 42.0, 23.0),
    KnownFood("French fries", "medium", 365.0, 4.0, 48.0, 17.0),
    KnownFood("Pasta, cooked", "1 cup", 220.0, 8.0, 43.0, 1.5),
    KnownFood("Maggi noodles", "1 pack", 380.0, 8.0, 52.0, 15.0),
    KnownFood("Soya chunks, dry", "50 g", 173.0, 26.0, 17.0, 0.5),
    KnownFood("Tofu", "100 g", 76.0, 8.0, 2.0, 5.0),
    KnownFood("Sprouts salad", "1 cup", 180.0, 12.0, 24.0, 3.0),
    KnownFood("Protein bar", "1 bar", 220.0, 20.0, 22.0, 7.0),
    KnownFood("Ice cream", "1 scoop", 210.0, 4.0, 26.0, 11.0),
    KnownFood("Chocolate", "40 g", 220.0, 3.0, 24.0, 13.0),
    KnownFood("Beer", "330 ml", 150.0, 1.0, 13.0, 0.0),
)

val Meals = listOf("Breakfast", "Lunch", "Dinner", "Snack")

/** Daily calorie goal from profile (Mifflin-St Jeor), or manual override. */
fun calorieGoal(settings: AppSettings, weightKg: Double?): Int {
    if (settings.calorieGoalOverride > 0) return settings.calorieGoalOverride
    val weight = weightKg ?: 70.0
    val height = if (settings.heightCm > 0) settings.heightCm else 170.0
    val age = if (settings.age > 0) settings.age else 30
    val bmr = 10 * weight + 6.25 * height - 5 * age + if (settings.sex == "Female") -161 else 5
    val maintenance = bmr * settings.activityFactor
    return (maintenance + settings.calorieAdjust).toInt().coerceAtLeast(1200)
}

/** Ask Gemini (user's own key) to estimate nutrition for text or a photo. */
suspend fun estimateWithGemini(
    apiKey: String,
    model: String,
    text: String?,
    imageBase64: String?,
): List<FoodEntry> = withContext(Dispatchers.IO) {
    val prompt = "Estimate nutrition for this food. Reply with ONLY a JSON array, no other text. " +
        "Each item: {\"name\": string, \"kcal\": number, \"protein\": grams, \"carbs\": grams, \"fat\": grams}. " +
        "Use realistic Indian home portions when unclear." +
        (text?.let { " Food: $it" } ?: " Food is in the photo.")
    val parts = JSONArray().put(JSONObject().put("text", prompt))
    if (imageBase64 != null) {
        parts.put(
            JSONObject().put(
                "inline_data",
                JSONObject().put("mime_type", "image/jpeg").put("data", imageBase64)
            )
        )
    }
    val body = JSONObject().put(
        "contents",
        JSONArray().put(JSONObject().put("parts", parts))
    )
    val url = URL(
        "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
    )
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        setRequestProperty("Content-Type", "application/json")
        doOutput = true
        connectTimeout = 30000
        readTimeout = 60000
    }
    connection.outputStream.use { it.write(body.toString().toByteArray()) }
    val responseText = if (connection.responseCode in 200..299) {
        connection.inputStream.bufferedReader().readText()
    } else {
        val error = connection.errorStream?.bufferedReader()?.readText() ?: ""
        throw Exception("Gemini ${connection.responseCode}: ${error.take(200)}")
    }
    val reply = JSONObject(responseText)
        .getJSONArray("candidates").getJSONObject(0)
        .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
        .optString("text")
    val start = reply.indexOf('[')
    val end = reply.lastIndexOf(']')
    if (start < 0 || end <= start) throw Exception("AI reply was not readable. Try again.")
    val array = JSONArray(reply.substring(start, end + 1))
    List(array.length()) { i ->
        val o = array.getJSONObject(i)
        FoodEntry(
            o.optString("name", "Food"), "Snack",
            o.optDouble("kcal"), o.optDouble("protein"),
            o.optDouble("carbs"), o.optDouble("fat"),
        )
    }
}

fun imageToBase64(context: Context, uri: Uri): String? {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    val bitmap = BitmapFactory.decodeStream(input) ?: return null
    val maxSide = 1024
    val scale = maxOf(bitmap.width, bitmap.height).toFloat() / maxSide
    val scaled = if (scale > 1) {
        Bitmap.createScaledBitmap(
            bitmap, (bitmap.width / scale).toInt(), (bitmap.height / scale).toInt(), true
        )
    } else bitmap
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@Composable
fun FoodScreen(
    foodDays: Map<String, FoodDay>,
    goalKcal: Int,
    geminiKey: String,
    geminiModel: String,
    onChange: (String, FoodDay) -> Unit,
    onPickPhoto: ((Uri?) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var date by remember { mutableStateOf(LocalDate.now()) }
    var meal by remember { mutableStateOf("Lunch") }
    var search by remember { mutableStateOf("") }
    var aiText by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customKcal by remember { mutableStateOf("") }
    var customProtein by remember { mutableStateOf("") }

    val day = foodDays[date.toString()] ?: FoodDay()
    fun save(updated: FoodDay) = onChange(date.toString(), updated)
    fun addEntries(entries: List<FoodEntry>) {
        save(day.copy(entries = day.entries + entries.map { it.copy(meal = meal) }))
    }
    fun runAi(text: String?, image: String?) {
        if (geminiKey.isBlank()) {
            message = "Add your free Gemini API key in Settings → Food AI first " +
                "(aistudio.google.com/apikey)."
            return
        }
        busy = true
        message = "Asking AI…"
        scope.launch {
            try {
                val entries = estimateWithGemini(geminiKey, geminiModel, text, image)
                if (entries.isEmpty()) {
                    message = "AI found no food. Try describing it."
                } else {
                    addEntries(entries)
                    message = "Added ${entries.size} item(s) from AI estimate — check the numbers."
                    aiText = ""
                }
            } catch (e: Exception) {
                message = e.message ?: "AI estimate failed."
            } finally {
                busy = false
            }
        }
    }

    LazyColumn(
        Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScreenTitle("Food", "Say it, snap it, or type it. Check the numbers, then they go in your diary.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("‹", false, label = "Previous day") { date = date.minusDays(1) }
                    Text(
                        when (date) {
                            LocalDate.now() -> "Today"
                            LocalDate.now().minusDays(1) -> "Yesterday"
                            else -> date.toString()
                        },
                        Modifier.weight(1f), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    )
                    Pill("›", false, label = "Next day") {
                        if (date.isBefore(LocalDate.now())) date = date.plusDays(1)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${day.kcal.toInt()} / $goalKcal kcal",
                    color = Ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                )
                Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(PanelSoft)) {
                    Box(
                        Modifier.fillMaxWidth((day.kcal.toFloat() / goalKcal.coerceAtLeast(1)).coerceIn(0f, 1f))
                            .height(12.dp).clip(CircleShape).background(BrandBrush)
                    )
                }
                Text(
                    "${(goalKcal - day.kcal).toInt()} kcal left · Protein ${day.protein.toInt()} g · " +
                        "Carbs ${day.carbs.toInt()} g · Fat ${day.fat.toInt()} g",
                    color = Quiet, fontSize = 13.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Water ${day.waterMl} ml", Modifier.weight(1f), color = Ink, fontSize = 14.sp)
                    Pill("+250 ml", false) { save(day.copy(waterMl = day.waterMl + 250)) }
                    Pill("−250", false) { save(day.copy(waterMl = (day.waterMl - 250).coerceAtLeast(0))) }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add to", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (m in Meals) Pill(m, meal == m) { meal = m }
                }
                Text("AI estimate (your Gemini key)", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                BasicTextField(
                    aiText, { aiText = it }, Modifier.fillMaxWidth(),
                    textStyle = Body, singleLine = true, cursorBrush = SolidColor(Brand),
                    decorationBox = { field ->
                        Box(Modifier.card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                            if (aiText.isEmpty()) {
                                Text("e.g. 2 roti, dal and chicken curry", color = Quiet, fontSize = 15.sp)
                            }
                            field()
                        }
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(if (busy) "Working…" else "✨ Estimate from text", false, color = Good) {
                        if (!busy && aiText.isNotBlank()) runAi(aiText, null)
                    }
                    Pill("📷 Snap food photo", false) {
                        if (!busy) onPickPhoto { uri ->
                            if (uri != null) {
                                val base64 = imageToBase64(context, uri)
                                if (base64 != null) runAi(null, base64)
                                else message = "Could not read that photo."
                            }
                        }
                    }
                }
                if (message != null) Text(message!!, color = Quiet, fontSize = 12.sp)
            }
        }
        if (day.entries.isNotEmpty()) {
            item {
                Text("Diary · ${date}", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            items(day.entries.withIndex().toList(), key = { it.index }) { (index, entry) ->
                Row(
                    Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${entry.meal} · P ${entry.protein.toInt()}g · C ${entry.carbs.toInt()}g · F ${entry.fat.toInt()}g",
                            color = Quiet, fontSize = 12.sp,
                        )
                    }
                    Text("${entry.kcal.toInt()} kcal", color = Brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Pill("✕", false, label = "Remove ${entry.name}") {
                        save(day.copy(entries = day.entries.filterIndexed { i, _ -> i != index }))
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().card().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quick add foods", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                BasicTextField(
                    search, { search = it }, Modifier.fillMaxWidth(),
                    textStyle = Body, singleLine = true, cursorBrush = SolidColor(Brand),
                    decorationBox = { field ->
                        Box(Modifier.card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                            if (search.isEmpty()) Text("Search foods…", color = Quiet, fontSize = 15.sp)
                            field()
                        }
                    },
                )
            }
        }
        val shownFoods = KnownFoods.filter { it.name.contains(search.trim(), ignoreCase = true) }
        items(shownFoods, key = { it.name }) { food ->
            Row(
                Modifier.fillMaxWidth().card().pressable {
                    addEntries(
                        listOf(
                            FoodEntry(
                                "${food.name} (${food.serving})", meal,
                                food.kcal, food.protein, food.carbs, food.fat,
                            )
                        )
                    )
                    message = "Added ${food.name} to $meal."
                }.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(food.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${food.serving} · P ${food.protein.toInt()}g · C ${food.carbs.toInt()}g · F ${food.fat.toInt()}g",
                        color = Quiet, fontSize = 12.sp,
                    )
                }
                Text("${food.kcal.toInt()} kcal", color = Brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().card().padding(18.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Add manually", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                BasicTextField(
                    customName, { customName = it }, Modifier.fillMaxWidth(),
                    textStyle = Body, singleLine = true, cursorBrush = SolidColor(Brand),
                    decorationBox = { field ->
                        Box(Modifier.card(PanelSoft).padding(horizontal = 14.dp, vertical = 11.dp)) {
                            if (customName.isEmpty()) Text("Food name", color = Quiet, fontSize = 15.sp)
                            field()
                        }
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NumberField("Calories (kcal)", customKcal, Modifier.weight(1f)) { customKcal = it }
                    NumberField("Protein (g)", customProtein, Modifier.weight(1f)) { customProtein = it }
                }
                Pill("+ Add to $meal", true, color = Good) {
                    val kcal = customKcal.toDoubleOrNull()
                    if (customName.isNotBlank() && kcal != null) {
                        addEntries(
                            listOf(
                                FoodEntry(
                                    customName.trim(), meal, kcal,
                                    customProtein.toDoubleOrNull() ?: 0.0, 0.0, 0.0,
                                )
                            )
                        )
                        customName = ""; customKcal = ""; customProtein = ""
                    }
                }
                Text(
                    "Food diary inspired by Fud AI (open source, MIT). AI estimates are " +
                        "approximations — check the numbers before trusting them.",
                    color = Quiet, fontSize = 12.sp,
                )
            }
        }
    }
}
