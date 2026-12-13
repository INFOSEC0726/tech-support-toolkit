package com.techsupport.toolkit

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.BreakIterator
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.util.Base64
import java.util.Locale
import java.util.UUID
import kotlin.math.*

internal enum class Category(val en: String, val hi: String, val symbol: String) {
    PDF("PDF","पीडीएफ",""), Image("Image","छवि",""), Media("Audio and video","ऑडियो और वीडियो",""), Files("Files","फ़ाइलें",""),
    Text("Text", "पाठ", "Aa"), Calculator("Calculators", "गणना", "＋"),
    Conversion("Conversions", "रूपांतरण", "⇄"), Developer("Developer", "डेवलपर", "{ }"),
    Security("Privacy & checksums", "गोपनीयता", "#"), Utility("Utilities", "उपयोगिताएँ", "◈")
}
internal data class Field(val en: String, val hi: String)
internal data class Tool(
    val id: Int, val en: String, val hi: String, val category: Category,
    val fields: List<Field>, val file: FileSpec? = null, val process: ((List<String>) -> String)?
)
private val input = Field("Input text", "इनपुट पाठ")
private val random = SecureRandom()
private val precision = MathContext.DECIMAL128
private fun String.num(): BigDecimal {
    val value=trim()
    require(value.length in 1..128) { "Enter a number of at most 128 characters." }
    val number=value.toBigDecimal(precision)
    require(number.scale() in -1000..1000) { "Use a smaller exponent." }
    return number
}
private fun BigDecimal.show() = stripTrailingZeros().toPlainString()
private fun List<String>.numbers() = first().trim().split(Regex("[,\\s]+")).map { it.num() }
private fun names(vararg pairs: Pair<String, String>) = pairs.map { Field(it.first, it.second) }
private fun words(text: String): Int {
    val boundaries = BreakIterator.getWordInstance(Locale.ROOT)
    boundaries.setText(text)
    var start = boundaries.first()
    var count = 0
    while (true) {
        val end = boundaries.next()
        if (end == BreakIterator.DONE) return count
        if (text.substring(start, end).codePoints().anyMatch(Character::isLetterOrDigit)) count++
        start = end
    }
}
private fun expression(text: String, scientific: Boolean): BigDecimal {
    val tokens = Regex("[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+|[a-z]+|[^\\s]").findAll(text.lowercase(Locale.ROOT)).map { it.value }.toList()
    require(tokens.size in 1..128) { "Enter an expression of at most 128 tokens." }
    var index = 0
    fun take(token: String): Boolean {
        if (tokens.getOrNull(index) != token) return false
        index++
        return true
    }
    fun parse(minimum: Int): BigDecimal {
        val token = tokens.getOrNull(index++) ?: error("Expected a number.")
        var left = when (token) {
            "(" -> parse(0).also { require(take(")")) { "Missing closing parenthesis." } }
            "-", "+" -> parse(2).let { if (token == "-") -it else it }
            "pi", "e" -> { require(scientific); BigDecimal.valueOf(if (token == "pi") PI else E) }
            "sqrt", "sin", "cos", "tan", "ln", "log" -> {
                require(scientific && take("(")) { "Use a function followed by parentheses." }
                val x = parse(0).toDouble()
                require(take(")")) { "Missing closing parenthesis." }
                val result = when (token) {
                    "sqrt" -> sqrt(x); "sin" -> sin(x); "cos" -> cos(x)
                    "tan" -> tan(x); "ln" -> ln(x); else -> log10(x)
                }
                require(result.isFinite()) { "The function result is outside its supported range." }
                BigDecimal.valueOf(result)
            }
            else -> token.num()
        }
        while (index < tokens.size) {
            val op = tokens[index]
            val power = when (op) { "+", "-" -> 1; "*", "/" -> 2; "^" -> if (scientific) 3 else 0; else -> 0 }
            if (power <= minimum) break
            index++
            val right = parse(if (op == "^") power - 1 else power)
            left = when (op) {
                "+" -> left.add(right, precision); "-" -> left.subtract(right, precision)
                "*" -> left.multiply(right, precision); "/" -> left.divide(right, precision)
                else -> {
                    val exponent = right.intValueExact()
                    require(exponent in -100..100) { "Use an integer exponent from −100 to 100." }
                    left.pow(exponent, precision)
                }
            }
        }
        require(left.scale() in -12000..12000) { "This expression exceeds the supported range." }
        return left
    }
    val result = parse(0)
    require(index == tokens.size) { "Unexpected token: ${tokens[index]}." }
    return result
}
private fun ratio(a: BigInteger, b: BigInteger, separator: String): String {
    require(b != BigInteger.ZERO) { "The second value must be nonzero." }
    val divisor = a.gcd(b).let { if (b.signum() < 0) it.negate() else it }
    return "${a / divisor}$separator${b / divisor}"
}

internal val tools = buildList {
    fun add(id: Int, en: String, hi: String, category: Category, fields: List<Field> = listOf(input), run: (List<String>) -> String) =
        add(Tool(id, en, hi, category, fields, process=run))
    val text = Category.Text
    add(86,"Word Counter","शब्द गणक",text) { words(it[0]).toString() }
    add(87,"Character Counter","वर्ण गणक",text) { it[0].codePointCount(0,it[0].length).toString() }
    add(88,"Text Case Converter","अक्षर बदलें",text,names("Text" to "पाठ","upper or lower" to "upper या lower")) {
        when(it[1].trim().lowercase(Locale.ROOT)) { "upper" -> it[0].uppercase(Locale.ROOT); "lower" -> it[0].lowercase(Locale.ROOT); else -> error("Choose upper or lower.") }
    }
    add(89,"Remove Duplicate Lines","दोहराई गई पंक्तियाँ हटाएँ",text) { it[0].lineSequence().distinct().joinToString("\n") }
    add(90,"Remove Extra Spaces","अतिरिक्त रिक्तियाँ हटाएँ",text) { it[0].lineSequence().joinToString("\n") { line -> line.trim().replace(Regex("[\\p{Zs}\\t]+")," ") } }
    add(91,"Text Sorter","पंक्तियाँ क्रमबद्ध करें",text) { it[0].lineSequence().sorted().joinToString("\n") }
    add(92,"Find and Replace","ढूँढें और बदलें",text,names("Text" to "पाठ","Find" to "ढूँढें","Replace with" to "इससे बदलें")) {
        require(it[1].isNotEmpty()) { "Enter text to find." }; it[0].replace(it[1],it[2])
    }
    add(96,"Text Reverser","पाठ उलटें",text) { fields ->
        val value = fields[0]
        Regex("\\X").findAll(value).map { it.value }.toList().asReversed().joinToString("")
    }
    val calc = Category.Calculator
    val expr = names("Expression, e.g. (2 + 3) * 4" to "व्यंजक, जैसे (2 + 3) * 4")
    add(101,"Standard Calculator","सामान्य कैलकुलेटर",calc,expr) { expression(it[0],false).show() }
    add(102,"Scientific Calculator","वैज्ञानिक कैलकुलेटर",calc,names("Expression, e.g. sin(pi / 2) or 2^3 · radians" to "व्यंजक, जैसे sin(pi / 2) · रेडियन")) { expression(it[0],true).show() }
    val rate = names("Amount" to "राशि","Rate (%)" to "दर (%)")
    add(103,"Percentage Calculator","प्रतिशत गणक",calc,rate) { (it[0].num()*it[1].num()).movePointLeft(2).show() }
    add(104,"GST Calculator","जीएसटी गणक",calc,rate) {
        val amount=it[0].num(); val taxRate=it[1].num(); require(amount.signum()>=0 && taxRate.signum()>=0)
        val tax=(amount*taxRate).movePointLeft(2); "GST: ${tax.show()}\nTotal: ${(amount+tax).show()}"
    }
    add(105,"Discount Calculator","छूट गणक",calc,rate) {
        val amount=it[0].num(); val percent=it[1].num(); require(amount.signum()>=0 && percent in BigDecimal.ZERO..BigDecimal(100))
        (amount-(amount*percent).movePointLeft(2)).show()
    }
    val dates = names("Start (YYYY-MM-DD)" to "आरंभ (YYYY-MM-DD)","End (YYYY-MM-DD)" to "अंत (YYYY-MM-DD)")
    add(106,"Age Calculator","आयु गणक",calc,dates) {
        val start=LocalDate.parse(it[0]); val end=LocalDate.parse(it[1]); require(end>=start)
        val age=Period.between(start,end); "Years: ${age.years}\nMonths: ${age.months}\nDays: ${age.days}"
    }
    add(107,"Date Difference Calculator","दिनांक अंतर",calc,dates) { java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(it[0]),LocalDate.parse(it[1])).toString() }
    add(108,"EMI Calculator","ईएमआई गणक",calc,names("Principal" to "मूलधन","Annual rate (%)" to "वार्षिक दर (%)","Months" to "महीने")) {
        val principal=it[0].num(); val annual=it[1].num(); val months=it[2].trim().toInt()
        require(principal.signum()>=0 && annual in BigDecimal.ZERO..BigDecimal(1000) && months in 1..1200)
        val monthly=annual.divide(BigDecimal(1200),precision)
        val payment=if(monthly.signum()==0) principal.divide(BigDecimal(months),precision) else {
            val discount=(BigDecimal.ONE+monthly).pow(-months,precision)
            (principal*monthly).divide(BigDecimal.ONE-discount,precision)
        }
        "${payment.setScale(2,java.math.RoundingMode.HALF_UP)} per month\nFixed rate, monthly compounding, no fees."
    }
    val interest = names("Principal" to "मूलधन","Annual rate (%)" to "वार्षिक दर (%)","Years" to "वर्ष")
    add(109,"Simple Interest Calculator","साधारण ब्याज",calc,interest) {
        val (p,r,t)=it.map(String::num); require(p.signum()>=0 && r.signum()>=0 && t.signum()>=0)
        "Interest: ${(p*r*t).movePointLeft(2).show()}"
    }
    add(110,"Compound Interest Calculator","चक्रवृद्धि ब्याज",calc,interest) {
        val (p,r,t)=it.map(String::num); val years=t.intValueExact()
        require(p.signum()>=0 && r in BigDecimal.ZERO..BigDecimal(1000) && years in 0..1200)
        val amount=p*(BigDecimal.ONE+r.movePointLeft(2)).pow(years,precision)
        "Interest: ${(amount-p).round(precision).show()}\nTotal: ${amount.round(precision).show()}\nCompounded annually."
    }
    add(111,"Profit and Loss Calculator","लाभ और हानि",calc,names("Cost" to "लागत","Sale price" to "बिक्री मूल्य")) {
        val (cost,sale)=it.map(String::num); require(cost.signum()>0 && sale.signum()>=0)
        val difference=sale-cost; "${difference.show()} (${difference.movePointRight(2).divide(cost,precision).show()}%)"
    }
    add(112,"Average Calculator","औसत गणक",calc,names("Numbers separated by spaces or commas" to "रिक्ति या अल्पविराम से अलग संख्याएँ")) {
        val list=it.numbers(); list.reduce(BigDecimal::add).divide(BigDecimal(list.size),precision).show()
    }
    val ints=names("First integer" to "पहली पूर्णांक संख्या","Second integer" to "दूसरी पूर्णांक संख्या")
    add(113,"Fraction Calculator","भिन्न सरल करें",calc,ints) { ratio(it[0].trim().toBigInteger(),it[1].trim().toBigInteger(),"/") }
    add(114,"Time Calculator","समय गणक",calc,names("First duration (e.g. PT2H30M)" to "पहली अवधि (जैसे PT2H30M)","Second duration (e.g. PT45M)" to "दूसरी अवधि (जैसे PT45M)")) {
        Duration.parse(it[0].trim()).plus(Duration.parse(it[1].trim())).toString()
    }
    add(115,"Ratio Calculator","अनुपात गणक",calc,ints) { ratio(it[0].trim().toBigInteger(),it[1].trim().toBigInteger(),":") }
    val dev=Category.Developer
    add(119,"Base64 Encoder","बेस64 एनकोडर",dev) { Base64.getEncoder().encodeToString(it[0].toByteArray()) }
    add(120,"Base64 Decoder","बेस64 डिकोडर",dev) { Base64.getDecoder().decode(it[0].trim()).decodeToString(throwOnInvalidSequence=true) }
    add(121,"URL Encoder","यूआरएल एनकोडर",dev) { URLEncoder.encode(it[0],"UTF-8") }
    add(122,"URL Decoder","यूआरएल डिकोडर",dev) { URLDecoder.decode(it[0],"UTF-8") }
    add(123,"UUID Generator","यूयूआईडी जनरेटर",dev,emptyList()) { UUID.randomUUID().toString() }
    add(128,"Timestamp Converter","टाइमस्टैम्प रूपांतरण",dev,names("Unix seconds or ISO-8601 instant" to "यूनिक्स सेकंड या ISO-8601 समय")) {
        val value=it[0].trim(); value.toLongOrNull()?.let { epoch -> Instant.ofEpochSecond(epoch).toString() } ?: Instant.parse(value).epochSecond.toString()
    }
    add(129,"HEX Color Converter","हेक्स रंग रूपांतरण",dev,names("Hex color (e.g. #12ABEF)" to "हेक्स रंग (जैसे #12ABEF)")) {
        val hex=it[0].trim().removePrefix("#"); require(hex.matches(Regex("[0-9a-fA-F]{6}")))
        val c=hex.toInt(16); "rgb(${c shr 16}, ${c shr 8 and 255}, ${c and 255})"
    }
    add(130,"Number Base Converter","संख्या आधार रूपांतरण",dev,names("Number" to "संख्या","From base (2–36)" to "मूल आधार (2–36)","To base (2–36)" to "लक्ष्य आधार (2–36)")) {
        val from=it[1].trim().toInt(); val to=it[2].trim().toInt(); require(from in 2..36 && to in 2..36)
        require(it[0].length<=4096); BigInteger(it[0].trim(),from).toString(to)
    }
    addAll(conversions())
    addAll(documentTools)
    add(csvViewer)
    addAll(localAnalysisTools)
    addAll(codeTools)
    addAll(scannerTools)
    addAll(deskTools)
    addAll(speechTools)
    addAll(fileTools)
    addAll(fileOperationTools)
    addAll(pdfOperationTools)
    addAll(remuxTools)
    addAll(imageStudioTools)
    val security=Category.Security
    add(71,"Password Generator","पासवर्ड जनरेटर",security,names("Length (16–128)" to "लंबाई (16–128)")) {
        val length=it[0].trim().toInt(); require(length in 16..128)
        val alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#%+_-"
        buildString { repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) } }
    }
    for ((id, algorithm) in listOf(75 to "SHA-256",76 to "SHA-512",77 to "SHA-1",78 to "MD5")) {
        val label=if(id>=77) "$algorithm legacy checksum" else "$algorithm Generator"
        add(id,label,"$algorithm चेकसम",security) { v -> MessageDigest.getInstance(algorithm).digest(v[0].toByteArray()).joinToString("") { "%02x".format(it) } }
    }
    add(79,"Hash Comparison","हैश तुलना",security,names("First hexadecimal hash" to "पहला हेक्स हैश","Second hexadecimal hash" to "दूसरा हेक्स हैश")) {
        val (a,b)=it.map { value -> value.trim().lowercase(Locale.ROOT).also { hash -> require(hash.length in setOf(32,40,64,128) && hash.all { ch -> ch in "0123456789abcdef" }) } }
        if (MessageDigest.isEqual(a.toByteArray(),b.toByteArray())) "Match" else "Different"
    }
    add(85,"Secure Random Generator","सुरक्षित यादृच्छिक जनरेटर",security,names("Number of random bytes (1–256)" to "यादृच्छिक बाइट (1–256)")) {
        val size=it[0].trim().toInt(); require(size in 1..256)
        ByteArray(size).also(random::nextBytes).joinToString("") { "%02x".format(it) }
    }
    add(149,"Random Name Picker","यादृच्छिक नाम",Category.Utility,names("One name per line, or minimum integer for range mode" to "हर पंक्ति में एक नाम या न्यूनतम पूर्णांक","Maximum integer (optional range mode)" to "अधिकतम पूर्णांक (वैकल्पिक)")) {
        if(it[1].isBlank()) return@add pickName(it[0])
        val min=it[0].trim().toBigInteger(); val max=it[1].trim().toBigInteger()
        require(max>=min && min.bitLength()<=4096 && max.bitLength()<=4096)
        val range=max-min+BigInteger.ONE
        var value: BigInteger
        do { value=BigInteger(range.bitLength(),random) } while(value>=range)
        (min+value).toString()
    }
}.sortedBy(Tool::id)

private fun conversions(): List<Tool> {
    val fields=names("Value" to "मान","From unit" to "मूल इकाई","To unit" to "लक्ष्य इकाई")
    fun scaled(id: Int,en: String,hi: String,vararg factors: Pair<String,String>): Tool {
        val units=factors.toMap()
        val suffix=units.keys.joinToString(", ")
        return Tool(id,en,hi,Category.Conversion,fields.mapIndexed { i,f -> if(i==0) f else Field("${f.en} ($suffix)","${f.hi} ($suffix)") }) {
            val value=it[0].num()
            val from=units[it[1].trim()]?.num() ?: error("Choose a supported source unit.")
            val to=units[it[2].trim()]?.num() ?: error("Choose a supported destination unit.")
            value.multiply(from,precision).divide(to,precision).show()
        }
    }
    return listOf(
        scaled(131,"Length Converter","लंबाई रूपांतरण","m" to "1","km" to "1000","cm" to ".01","mm" to ".001","in" to ".0254","ft" to ".3048","yd" to ".9144","mi" to "1609.344"),
        scaled(132,"Weight Converter","भार रूपांतरण","kg" to "1","g" to ".001","mg" to ".000001","lb" to ".45359237","oz" to ".028349523125"),
        Tool(133,"Temperature Converter","तापमान रूपांतरण",Category.Conversion,names("Value" to "मान","From (C, F, K)" to "मूल (C, F, K)","To (C, F, K)" to "लक्ष्य (C, F, K)")) {
            val value=it[0].num(); val offset=BigDecimal("273.15")
            val c=when(it[1].trim().uppercase(Locale.ROOT)) {
                "C" -> value; "K" -> value-offset
                "F" -> ((value-BigDecimal(32))*BigDecimal(5)).divide(BigDecimal(9),precision)
                else -> error("Choose C, F, or K.")
            }
            require(c>=-offset) { "Temperature is below absolute zero." }
            when(it[2].trim().uppercase(Locale.ROOT)) {
                "C" -> c; "K" -> c+offset; "F" -> (c*BigDecimal(9)).divide(BigDecimal(5),precision)+BigDecimal(32)
                else -> error("Choose C, F, or K.")
            }.round(precision).show()
        },
        scaled(134,"Area Converter","क्षेत्रफल रूपांतरण","m²" to "1","km²" to "1000000","ft²" to ".09290304","ha" to "10000","acre" to "4046.8564224"),
        scaled(135,"Volume Converter","आयतन रूपांतरण","L" to "1","mL" to ".001","m³" to "1000","US gal" to "3.785411784","UK gal" to "4.54609"),
        scaled(136,"Speed Converter","गति रूपांतरण","km/h" to "1","m/s" to "3.6","mph" to "1.609344","kn" to "1.852"),
        scaled(137,"Digital Storage Converter","डिजिटल भंडारण रूपांतरण","B" to "1","kB" to "1000","MB" to "1000000","GB" to "1000000000","KiB" to "1024","MiB" to "1048576","GiB" to "1073741824"),
        scaled(138,"Pressure Converter","दाब रूपांतरण","Pa" to "1","kPa" to "1000","bar" to "100000","atm" to "101325","psi" to "6894.757293168361"),
        scaled(139,"Energy Converter","ऊर्जा रूपांतरण","J" to "1","kJ" to "1000","kWh" to "3600000","kcal" to "4184","BTU" to "1055.05585262"),
        scaled(140,"Power Converter","शक्ति रूपांतरण","W" to "1","kW" to "1000","MW" to "1000000","hp" to "745.6998715822702")
    )
}
