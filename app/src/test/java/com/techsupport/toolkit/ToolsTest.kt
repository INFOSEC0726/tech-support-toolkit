package com.techsupport.toolkit

import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class ToolsTest {
    private fun run(id:Int,vararg inputs:String) = tools.single { it.id==id }.process!!.invoke(inputs.toList())
    private fun expect(id:Int,expected:String,vararg inputs:String) = assertEquals(expected,run(id,*inputs))

    @Test fun tool75() = expect(75, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", "abc")
    @Test fun tool76() = expect(76, "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f", "abc")
    @Test fun tool77() = expect(77, "a9993e364706816aba3e25717850c26c9cd0d89d", "abc")
    @Test fun tool78() = expect(78, "900150983cd24fb0d6963f7d28e17f72", "abc")
    @Test fun tool79() = expect(79, "Match", "900150983cd24fb0d6963f7d28e17f72", "900150983CD24FB0D6963F7D28E17F72")
    @Test fun tool86() = expect(86, "3", "Hello, world! नमस्ते")
    @Test fun tool87() = expect(87, "2", "A😀")
    @Test fun tool88() = expect(88, "ABC", "abc", "upper")
    @Test fun tool89() = expect(89, "a\nb", "a\nb\na")
    @Test fun tool90() = expect(90, "a b", " a   b \t")
    @Test fun tool91() = expect(91, "a\nb", "b\na")
    @Test fun tool92() = expect(92, "z z", "ab ab", "ab", "z")
    @Test fun tool96() = expect(96, "😀a", "a😀")
    @Test fun tool101() = expect(101, "20", "(2 + 3) * 4")
    @Test fun tool102() = expect(102, "512", "2^3^2")
    @Test fun tool103() = expect(103, "30", "200", "15")
    @Test fun tool104() = expect(104, "GST: 18\nTotal: 118", "100", "18")
    @Test fun tool105() = expect(105, "60", "80", "25")
    @Test fun tool106() = expect(106, "Years: 4\nMonths: 0\nDays: 0", "2000-02-29", "2004-02-29")
    @Test fun tool107() = expect(107, "2", "2024-02-28", "2024-03-01")
    @Test fun tool108() = expect(108, "100.00 per month\nFixed rate, monthly compounding, no fees.", "1200", "0", "12")
    @Test fun tool109() = expect(109, "Interest: 100", "1000", "5", "2")
    @Test fun tool110() = expect(110, "Interest: 210\nTotal: 1210\nCompounded annually.", "1000", "10", "2")
    @Test fun tool111() = expect(111, "50 (25%)", "200", "250")
    @Test fun tool112() = expect(112, "2", "1, 2, 3")
    @Test fun tool113() = expect(113, "-2/3", "12", "-18")
    @Test fun tool114() = expect(114, "PT3H15M", "PT2H30M", "PT45M")
    @Test fun tool115() = expect(115, "2:5", "20", "50")
    @Test fun tool119() = expect(119, "aGVsbG8=", "hello")
    @Test fun tool120() = expect(120, "hello", "aGVsbG8=")
    @Test fun tool121() = expect(121, "caf%C3%A9+%2B", "café +")
    @Test fun tool122() = expect(122, "café +", "caf%C3%A9+%2B")
    @Test fun tool128() = expect(128, "1970-01-01T00:00:00Z", "0")
    @Test fun tool129() = expect(129, "rgb(18, 171, 239)", "#12ABEF")
    @Test fun tool130() = expect(130, "255", "ff", "16", "10")
    @Test fun tool131() = expect(131, "1609.344", "1", "mi", "m")
    @Test fun tool132() = expect(132, "0.45359237", "1", "lb", "kg")
    @Test fun tool133() = expect(133, "0", "32", "F", "C")
    @Test fun tool134() = expect(134, "0.09290304", "1", "ft²", "m²")
    @Test fun tool135() = expect(135, "4.54609", "1", "UK gal", "L")
    @Test fun tool136() = expect(136, "36", "10", "m/s", "km/h")
    @Test fun tool137() = expect(137, "1024", "1", "KiB", "B")
    @Test fun tool138() = expect(138, "101325", "1", "atm", "Pa")
    @Test fun tool139() = expect(139, "3600", "1", "kWh", "kJ")
    @Test fun tool140() = expect(140, "1000", "1", "kW", "W")
    @Test fun tool149() = expect(149, "10", "10", "10")
    @Test fun tool71() { assertTrue(run(71,"24").matches(Regex("[A-Za-z0-9!@#%+_\\-]{24}"))) }
    @Test fun tool85() { assertTrue(run(85,"16").matches(Regex("[a-f0-9]{32}"))) }
    @Test fun tool123() { assertEquals(4,UUID.fromString(run(123)).version()) }
    @Test fun rejectsInvalidInput() {
        assertThrows(ArithmeticException::class.java) { run(101,"4/0") }
        assertThrows(IllegalArgumentException::class.java) { run(133,"-1","K","C") }
        assertThrows(IllegalArgumentException::class.java) { run(120,"!") }
    }
    @Test fun moreReferenceCases() {
        expect(108,"1066.19 per month\nFixed rate, monthly compounding, no fees.","12000","12","12")
        expect(102,"-4","-2^2")
        expect(133,"0","-459.67","F","K")
        expect(137,"1000","1","kB","B")
    }
}
