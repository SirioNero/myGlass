package io.github.sirionero.myglass.search

import java.math.BigDecimal

/** What can be turned into one another. */
private enum class Kind { Length, Mass, Volume, Area, Speed, Time, Heat, Data, Energy, Power, Pressure }

/**
 * A measure: how it is written, how much of the first one of its [kind] it is, and the names it is typed with, in
 * English and in Italian, without accents. [usual] is what it is turned into when nobody says what: nothing for what
 * people write a number of for other reasons, as "5 min".
 */
private enum class Measure(val kind: Kind, val sign: String, amount: String, names: String, val usual: String? = null, less: String = "0") {
    Metre(Kind.Length, "m", "1", "metro,metri,meter,meters,metre,metres,mt", "ft"),
    Millimetre(Kind.Length, "mm", "0.001", "millimetro,millimetri,millimeter,millimeters,millimetre,millimetres", "in"),
    Centimetre(Kind.Length, "cm", "0.01", "centimetro,centimetri,centimeter,centimeters,centimetre,centimetres", "in"),
    Kilometre(Kind.Length, "km", "1000", "chilometro,chilometri,kilometer,kilometers,kilometre,kilometres", "mi"),
    Inch(Kind.Length, "in", "0.0254", "inch,inches,pollice,pollici,\"", "cm"),
    Foot(Kind.Length, "ft", "0.3048", "foot,feet,piede,piedi,'", "m"),
    Yard(Kind.Length, "yd", "0.9144", "yard,yards,iarda,iarde", "m"),
    Mile(Kind.Length, "mi", "1609.344", "mile,miles,miglio,miglia", "km"),
    SeaMile(Kind.Length, "nmi", "1852", "nautical mile,nautical miles,miglio marino,miglia marine,miglio nautico,miglia nautiche", "km"),

    Gram(Kind.Mass, "g", "1", "gr,grammo,grammi,gram,grams", "oz"),
    Milligram(Kind.Mass, "mg", "0.001", "milligrammo,milligrammi,milligram,milligrams", "g"),
    Hectogram(Kind.Mass, "hg", "100", "etto,etti", "g"),
    Kilogram(Kind.Mass, "kg", "1000", "chilo,chili,chilogrammo,chilogrammi,kilo,kilos,kilogram,kilograms", "lb"),
    Tonne(Kind.Mass, "t", "1000000", "tonnellata,tonnellate,tonne,tonnes", "lb"),
    Ounce(Kind.Mass, "oz", "28.349523125", "oncia,once,ounce,ounces", "g"),
    Pound(Kind.Mass, "lb", "453.59237", "lbs,libbra,libbre,pound,pounds", "kg"),
    Stone(Kind.Mass, "st", "6350.29318", "stone,stones", "kg"),

    Litre(Kind.Volume, "l", "1", "lt,litro,litri,liter,liters,litre,litres", "gal"),
    Millilitre(Kind.Volume, "ml", "0.001", "millilitro,millilitri,milliliter,milliliters,millilitre,millilitres", "fl oz"),
    Centilitre(Kind.Volume, "cl", "0.01", "centilitro,centilitri,centiliter,centiliters,centilitre,centilitres", "fl oz"),
    CubicMetre(Kind.Volume, "m³", "1000", "m3,mc,metro cubo,metri cubi,cubic meter,cubic meters,cubic metre,cubic metres", "l"),
    TeaSpoon(Kind.Volume, "tsp", "0.00492892159375", "teaspoon,teaspoons,cucchiaino,cucchiaini", "ml"),
    Spoon(Kind.Volume, "tbsp", "0.01478676478125", "tablespoon,tablespoons,cucchiaio,cucchiai", "ml"),
    FluidOunce(Kind.Volume, "fl oz", "0.0295735295625", "fluid ounce,fluid ounces,floz", "ml"),
    Cup(Kind.Volume, "cup", "0.2365882365", "cups,tazza,tazze", "ml"),
    Pint(Kind.Volume, "pt", "0.473176473", "pint,pints,pinta,pinte", "ml"),
    Quart(Kind.Volume, "qt", "0.946352946", "quart,quarts", "l"),
    Gallon(Kind.Volume, "gal", "3.785411784", "gallon,gallons,gallone,galloni", "l"),

    SquareMetre(Kind.Area, "m²", "1", "m2,mq,metro quadro,metro quadrato,metri quadri,metri quadrati,square meter,square meters,square metre,square metres,sqm", "ft²"),
    SquareCentimetre(Kind.Area, "cm²", "0.0001", "cm2,cmq,centimetri quadri,centimetri quadrati,square centimeters,square centimetres", "in²"),
    SquareKilometre(Kind.Area, "km²", "1000000", "km2,kmq,chilometri quadri,chilometri quadrati,square kilometers,square kilometres", "mi²"),
    Hectare(Kind.Area, "ha", "10000", "ettaro,ettari,hectare,hectares", "acre"),
    SquareInch(Kind.Area, "in²", "0.00064516", "in2,sq in,square inch,square inches,pollici quadrati", "cm²"),
    SquareFoot(Kind.Area, "ft²", "0.09290304", "ft2,sq ft,sqft,square foot,square feet,piedi quadri,piedi quadrati", "m²"),
    Acre(Kind.Area, "acre", "4046.8564224", "acres,acro,acri", "m²"),
    SquareMile(Kind.Area, "mi²", "2589988.110336", "mi2,sq mi,square mile,square miles,miglia quadrate", "km²"),

    KilometreAnHour(Kind.Speed, "km/h", "1", "kmh,kph,chilometri orari,chilometri all ora,kilometers per hour,kilometres per hour", "mph"),
    MetreASecond(Kind.Speed, "m/s", "3.6", "metri al secondo,meters per second,metres per second", "km/h"),
    MileAnHour(Kind.Speed, "mph", "1.609344", "mi/h,miglia orarie,miglia all ora,miles per hour", "km/h"),
    Knot(Kind.Speed, "kn", "1.852", "kt,kts,knot,knots,nodo,nodi", "km/h"),

    Second(Kind.Time, "s", "1", "sec,secondo,secondi,second,seconds"),
    Minute(Kind.Time, "min", "60", "minuto,minuti,minute,minutes"),
    Hour(Kind.Time, "h", "3600", "ora,ore,hour,hours,hr,hrs"),
    Day(Kind.Time, "d", "86400", "gg,giorno,giorni,day,days"),
    Week(Kind.Time, "wk", "604800", "settimana,settimane,week,weeks"),

    // Of temperatures the zero moves too: so many degrees from that of Celsius.
    Celsius(Kind.Heat, "°C", "1", "c,grado,gradi,grado centigrado,gradi centigradi,celsius,gradi celsius,degrees celsius,centigradi", "°F"),
    Fahrenheit(Kind.Heat, "°F", "0.55555555555555555555555555555555555", "f,fahrenheit,gradi fahrenheit,degrees fahrenheit", "°C", "32"),
    Kelvin(Kind.Heat, "K", "1", "kelvin", "°C", "273.15"),

    Byte(Kind.Data, "B", "1", "byte,bytes"),
    Kilobyte(Kind.Data, "KB", "1000", "kilobyte,kilobytes"),
    Megabyte(Kind.Data, "MB", "1000000", "mega,megabyte,megabytes"),
    Gigabyte(Kind.Data, "GB", "1000000000", "giga,gigabyte,gigabytes"),
    Terabyte(Kind.Data, "TB", "1000000000000", "tera,terabyte,terabytes"),
    Kibibyte(Kind.Data, "KiB", "1024", "kibibyte,kibibytes"),
    Mebibyte(Kind.Data, "MiB", "1048576", "mebibyte,mebibytes"),
    Gibibyte(Kind.Data, "GiB", "1073741824", "gibibyte,gibibytes"),
    Tebibyte(Kind.Data, "TiB", "1099511627776", "tebibyte,tebibytes"),

    Joule(Kind.Energy, "J", "1", "joule,joules", "kcal"),
    Kilojoule(Kind.Energy, "kJ", "1000", "kilojoule,kilojoules", "kcal"),
    Kilocalorie(Kind.Energy, "kcal", "4184", "cal,caloria,calorie,chilocaloria,chilocalorie,calories,kilocalorie,kilocalories", "kJ"),
    WattHour(Kind.Energy, "Wh", "3600", "wattora,watt hour,watt hours", "kJ"),
    KilowattHour(Kind.Energy, "kWh", "3600000", "chilowattora,kilowatt hour,kilowatt hours", "kJ"),

    Watt(Kind.Power, "W", "1", "watt,watts", "CV"),
    Kilowatt(Kind.Power, "kW", "1000", "chilowatt,kilowatt,kilowatts", "CV"),
    Horse(Kind.Power, "CV", "735.49875", "ps,cavallo,cavalli,cavalli vapore,metric horsepower", "kW"),
    HorsePower(Kind.Power, "hp", "745.69987158227022", "horsepower,bhp", "kW"),

    Bar(Kind.Pressure, "bar", "100000", "bars", "psi"),
    Millibar(Kind.Pressure, "mbar", "100", "hpa,millibar,hectopascal,ettopascal", "mmHg"),
    Pascal(Kind.Pressure, "Pa", "1", "pascal", "mbar"),
    Kilopascal(Kind.Pressure, "kPa", "1000", "kilopascal,chilopascal", "psi"),
    Psi(Kind.Pressure, "psi", "6894.757293168361", "", "bar"),
    Atmosphere(Kind.Pressure, "atm", "101325", "atmosfera,atmosfere,atmosphere,atmospheres", "bar"),
    Mercury(Kind.Pressure, "mmHg", "133.322387415", "torr,millimetri di mercurio", "mbar"),
    ;

    val amount = amount.toBigDecimal()
    val less = less.toBigDecimal()
    val names: List<String> = (names.split(',') + sign).map(::measureName).filter { it.isNotEmpty() }
}

/** "km/h", "°C", "ft²" and "Metri Quadrati" as they are compared: small, with a space between the words and nothing else. */
private fun measureName(text: String): String = text.trim().lowercase().replace('²', '2').replace('³', '3').replace('’', '\'').replace('”', '"').replace("°", "")

private val byName: Map<String, Measure> by lazy { Measure.entries.flatMap { one -> one.names.map { it to one } }.toMap() }

/** One amount as another: "3,5 km" and "2,17 mi". */
class Turned(val from: String, val to: String, val amount: BigDecimal)

/** The words between a measure and the one that it is wanted in. */
private val into = setOf("in", "to", "a", "as", "into", "=", "->", "→", "sono")

/** A number, or a word with what is stuck to it: "3,5km", "5'11\"", "km/h", "°c". */
private val piece = Regex("[-−]?\\d[\\d.,]*|[\\p{L}°][\\p{L}\\d/²³’]*|['\"’”]|=|->|→")

/** "3,5 km in miles", "20 c in f", "5 ft 11 in in cm", "10 lb" alone: null for what is not an amount of something. */
fun turned(typed: String, numbers: Numbers): Turned? {
    if (typed.length > 60 || typed.none { it in '0'..'9' }) return null
    val pieces = piece.findAll(typed).map { it.value }.toList()
    // Something else is written among them: it is not an amount.
    if (pieces.sumOf { it.length } != typed.count { !it.isWhitespace() }) return null
    var at = 0

    /** The measure with the longest name from here on, and nothing if there is none. */
    fun measure(): Measure? {
        for (many in minOf(4, pieces.size - at) downTo 1) {
            val name = pieces.subList(at, at + many).joinToString(" ") { measureName(it) }.replace(" ' ", " ")
            byName[name]?.let { at += many; return it }
        }
        return null
    }

    var sum: BigDecimal? = null
    var first: Measure? = null
    val said = StringBuilder()
    while (at < pieces.size && (pieces[at][0] in '0'..'9' || pieces[at][0] in "-−")) {
        val number = numbers.read(pieces[at].trimStart('-', '−').trimEnd('.', ',')) ?: return null
        val below = pieces[at][0] !in '0'..'9'
        at++
        val of = measure() ?: return null
        // "5 ft 11 in" and "1 h 30 min" are one amount. Two temperatures are not.
        if (first != null && (first.kind != of.kind || of.kind == Kind.Heat)) return null
        if (below && (first != null || of.kind != Kind.Heat)) return null
        val signed = if (below) number.negate() else number
        sum = (sum ?: BigDecimal.ZERO) + (signed - of.less).multiply(of.amount, exact)
        if (said.isNotEmpty()) said.append(' ')
        said.append(numbers.write(signed)).append(' ').append(of.sign)
        first = first ?: of
    }
    if (first == null || sum == null) return null
    val asked = at < pieces.size
    if (at < pieces.size && pieces[at].lowercase() in into) at++
    val to = when {
        // Only one letter may be the beginning of a word: "5 m" of "5 minutes".
        !asked -> if (pieces.last().length == 1) null else first.usual?.let { byName[measureName(it)] }
        else -> measure()
    } ?: return null
    if (at < pieces.size || to == first || to.kind != first.kind) return null
    val amount = sum.divide(to.amount, exact) + to.less
    return Turned(said.toString(), to.sign, amount)
}
