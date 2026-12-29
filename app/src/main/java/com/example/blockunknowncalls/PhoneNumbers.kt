package com.example.blockunknowncalls

/** Interpretação e comparação de números de telefone brasileiros. */
object PhoneNumbers {

    /** DDDs em uso no Brasil e o estado de cada um. */
    val DDD_STATES: Map<String, String> = buildMap {
        fun add(state: String, vararg ddds: Int) = ddds.forEach { put(it.toString(), state) }
        add("São Paulo", 11, 12, 13, 14, 15, 16, 17, 18, 19)
        add("Rio de Janeiro", 21, 22, 24)
        add("Espírito Santo", 27, 28)
        add("Minas Gerais", 31, 32, 33, 34, 35, 37, 38)
        add("Paraná", 41, 42, 43, 44, 45, 46)
        add("Santa Catarina", 47, 48, 49)
        add("Rio Grande do Sul", 51, 53, 54, 55)
        add("Distrito Federal e Goiás", 61)
        add("Goiás", 62, 64)
        add("Tocantins", 63)
        add("Mato Grosso", 65, 66)
        add("Mato Grosso do Sul", 67)
        add("Acre", 68)
        add("Rondônia", 69)
        add("Bahia", 71, 73, 74, 75, 77)
        add("Sergipe", 79)
        add("Pernambuco", 81, 87)
        add("Alagoas", 82)
        add("Paraíba", 83)
        add("Rio Grande do Norte", 84)
        add("Ceará", 85, 88)
        add("Piauí", 86, 89)
        add("Pará", 91, 93, 94)
        add("Amazonas", 92, 97)
        add("Roraima", 95)
        add("Amapá", 96)
        add("Maranhão", 98, 99)
    }

    /**
     * DDD do número, ou null se não der para saber (número local sem DDD, privado,
     * estrangeiro, 0800/0303...). Aceita +55, 55, 0 e código de operadora (0 15 11 ...).
     */
    fun ddd(number: String): String? {
        var d = number.filter(Char::isDigit)
        if (number.trim().startsWith("+")) {
            if (!d.startsWith("55")) return null
            d = d.drop(2)
        } else if (d.startsWith("0055")) {
            d = d.drop(4)
        } else if (d.startsWith("55") && d.length in 12..13) {
            d = d.drop(2)
        }

        if (d.startsWith("0")) {
            d = when (d.length) {
                11, 12 -> d.drop(1) // 0 + DDD + número
                13, 14 -> d.drop(3) // 0 + operadora + DDD + número
                else -> return null
            }
        }

        val validLength = d.length == 10 || (d.length == 11 && d[2] == '9')
        return if (validLength) d.take(2).takeIf(DDD_STATES::containsKey) else null
    }

    /**
     * Compara pelos últimos 8 dígitos, ignorando DDI, 9º dígito e código de operadora.
     * Se os dois números têm DDD, ele também precisa ser o mesmo.
     * Números curtos precisam ser iguais.
     */
    fun sameNumber(a: String, b: String): Boolean {
        val da = a.filter(Char::isDigit)
        val db = b.filter(Char::isDigit)
        if (da.isEmpty() || db.isEmpty()) return false
        if (da.length < 8 || db.length < 8) return da == db
        if (da.takeLast(8) != db.takeLast(8)) return false

        val dddA = ddd(a)
        val dddB = ddd(b)
        return dddA == null || dddB == null || dddA == dddB
    }
}
