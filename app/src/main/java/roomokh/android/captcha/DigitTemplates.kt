package roomokh.android.captcha

/**
 * Per digit, the share of samples with ink in each cell of a [COLUMNS] x [ROWS]
 * grid over the glyph box.
 */
class DigitTemplates(private val aspects: FloatArray, private val cells: Array<FloatArray>) {

    /** Glyph width divided by height. */
    fun aspect(digit: Int): Float = aspects[digit]

    /** Bilinear lookup; [u] and [v] are 0..1 across the glyph box. */
    fun sample(digit: Int, u: Float, v: Float): Float {
        val x = (u * COLUMNS - 0.5f).coerceIn(0f, COLUMNS - 1f)
        val y = (v * ROWS - 0.5f).coerceIn(0f, ROWS - 1f)
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = minOf(x0 + 1, COLUMNS - 1)
        val y1 = minOf(y0 + 1, ROWS - 1)
        val grid = cells[digit]
        val top = grid[y0 * COLUMNS + x0] * (1 - (x - x0)) + grid[y0 * COLUMNS + x1] * (x - x0)
        val bottom = grid[y1 * COLUMNS + x0] * (1 - (x - x0)) + grid[y1 * COLUMNS + x1] * (x - x0)
        return top * (1 - (y - y0)) + bottom * (y - y0)
    }

    companion object {
        const val COLUMNS = 24
        const val ROWS = 32

        /** Averaged from training samples 001-120 only (no sample images are shipped). */
        val bundled: DigitTemplates by lazy { decode(ASPECTS, DATA) }

        /** [data] is base64 of 10 x [ROWS] x [COLUMNS] bytes. */
        fun decode(aspects: FloatArray, data: String): DigitTemplates {
            val bytes = java.util.Base64.getDecoder().decode(data)
            val size = COLUMNS * ROWS
            return DigitTemplates(aspects, Array(10) { d ->
                FloatArray(size) { i -> (bytes[d * size + i].toInt() and 255) / 255f }
            })
        }

        private val ASPECTS = floatArrayOf(
            0.6359f, 0.4375f, 0.6692f, 0.6506f, 0.7160f, 0.6703f, 0.6540f, 0.6646f, 0.6435f, 0.6535f,
        )

        private val DATA =
            "CQoKAAAAJzFEWn10fXhKPSYdJh0JAAAAMAATCi5CRWWowePZz761rKyGOxwcCQAKCgAJHVB4r9r2////////9ezhrlMnJhQK" +
            "ExIkVqzL4f////////////Xr4sN1TyELACNYndLq////9fXq6/Xs9fXz8+aof1cWEj990ez1//XrkHR0dISy1/T/8/PLnWgw" +
            "CnC84f////WQc14XCgpUmNT//+notpxBNqDd9P//9Ll0PigKAAAALJf///Xr4r1dVLDm////4HNXHxQTEwAAIYf1///r7cls" +
            "bLvz////1GwyHQoJCgALC0bU////9eF1cdT1///1tm0TEwAKExMKC1Ch9P//7OCTd+z////0qEYTExQLCwoKCS+M9P//6+Kh" +
            "oP//////jDUfAAAACgoJAB1z4v//9equuf//////ZSETChQACgAUADN99f////S2q/X////1Xx8ACgkAABQACixs6P//8+fG" +
            "z//////gQR8TCQAACQAAAEF96P//9fWxwfX///XdcyoKAAkcCgAAACqC9f//9POzuvX///XhbSseEwAAAAAACUyV9f////+d" +
            "0/P////efSMUAAoACQAJElWZ////9PWlsv/////gbDUKABwAAAAJJVaH9f//6N6htf/////gbSsdHQAKCgAAE2ON////6Od7" +
            "hfX////giFceEwoKAAAAJnyo////6d5wdev1///1l0MeCgolHQoKK5DP////4rxAWMH2///2qF86FAoAAAATZqj1///s0ZlI" +
            "PobR9f//2ZFYHR0ACgo6f7z1///tx3wuPHay4fX/9bxuKB4KCkp0qOz////ivlsSJU2CuOn////PpGtEUJKr4fX//+y5ai8K" +
            "HR9WsNXs////9evFz+L1////9c+HNAoAFBUrZbPV6//////////////1z4wzFhUTCgoTJ1m51eH//////////+vLczgKExMK" +
            "ABMJJS1YlJfJ0dHa4eHawHROORMKChwJCgoKChIaJFKAoaWim5lvVh4TEwoKCgoAAAAICAgAABEIAAgICAggOliGnZ2QkH1r" +
            "CAgIDx8QAAAICAAIEDlRm67J4NTAt6aUCAgACA8XCAkACRAoOXCZ2v//9+TU1ZmCAAAIGBAIAAkRERFCWqnn7///9+/m3p6O" +
            "AAAAAAkIABEJJk6K1e//////9u3k25eGCA8PGBERHDlHmcXc9vf///////fm3peGSVx5gpyewOTq9fX2//////////fn4KGR" +
            "mrPa7f/////////////////////v55uCusD39//////////////////////t4pmGrrru7v///////////f3////////37Kyi" +
            "n5/NzeLc28nV09PYz/T////////25Lq8Xmd0XmxbYGRqbVlTXcH////////27by8Dg4gFiUcEhkZERsbLan2///////27ry8" +
            "LBsSEQkJGQAACQAJJZnj9v/////27rq6EAAACAAACQgJCQkRK6Hm9v/////398S6CAkJAAAAAAkREAgZMYzn///////397ix" +
            "AAgYCQAJABERESo0NJXb///////29peeEAgICBAIAAkJERkqVp7U/////////56eAAAACAgAAAgQERAQKma39v///////6ur" +
            "CAgICAgICBERGREjO2W69v///////6mjFxcAAAAICAAAEBE0RXPE9////////762CAgAAAgICAgIABkhO3vR9v///////8a0" +
            "AAAAAAAAAAAAABEZPXe+7f//////9r6pAAAAAAAAAAgICBceTI+07f//////5cvCAAAACAgAAAAAAAgfQYiu5f//////4sK6" +
            "AAAAAAAICAgICAkhRXub3/f/////5dHFCAgAABERABkYEBAYP3ee1+////f25NTLCQkAAAkJABIRERERSG6S1e7//+3s5MnH" +
            "AAAAAAkJABERAAgYXoCXzef29+Xl27q3AAAAEAgAAAAAABEhS3CWxt/39+fn1bS0AAAAAAAIEAgAABEhS2GCutr29+Dg0KOX" +
            "AAgIAAAACAgPCBAQK0dbgrXCy87NtIp5AAYLDB0dRlRni5+ttJqll1ZBLxcLCwYAEQsXHyJfgKnU5+7t8+3o6MqxfjwWHBIG" +
            "DAwYJGGezevt+fP///////nu3atyIiEXFx0lbbXW4vH////5////////89afby8iDCh2vcjm+f//+d/LyOHz////+fngmGEp" +
            "HFSiutLz///gs11IPFiO0/n///n4zotRLnfCyvLy//OkWBI2GBgpS6r5///44qlYJ6DD2PH/+eFkLxkSBgAGGHPN+P/x5Mqg" +
            "LqC53/L/+bFWHhcAAAAAJUev+P//6+GmUJC63vL47YA2FwwRDAAGHyyk7P//7OWlSIGkxd3j0VYlBgAYDQ0GDTSe8v//7NmE" +
            "UH6QrMPRsj8ABgAZEw0NMUC7+f//8uSlRkpCWl5iThgABhIGDRkZLWLy////8eFxKC4oOzUvEgYGAAYSEQwYQKv5////6bg/" +
            "EQAGBgsGBgYAAAAGBhdQhPj////4zXQeFwsFAAAGAAAABgYRLVKV3/n////GuCkGDAYFCwAFAAUFEEJqh7rk/////+WqRAYA" +
            "BgYAAAAABgYLRXa10ev////z4pRREQwMBQUFCxAGBgtflLXs7P////Lmlz4RBgsMFhELERILKVqlve3x////7KV1LRERBgAA" +
            "FhAGBh0qbrLX8fj5//nimz4eDAwAAAYMBgYGEDl7wN3y////889fMwwGBgAAABARBgYXSqLZ7PL/+fPar1EzHBAACwsABQUF" +
            "DAZMssrf8v/y8d1wRCwhEAsFEAsFAAsFCyeBx9fr//LryX45NCwWEAsLFRUGCxARFm2jy97x///mnWEzNyojIhshISwmPicX" +
            "PqTM4Ovx///ouZ+cmZakpqSkoZujo4NUaL3S5Ob5//////////////n5+e3t89qtjtPg5ub5//////////////////n5+eDO" +
            "leDZ7O35//////////////////Pz8+bDssvU4un0+fr5+fn5+fnz8/Ts7dvZ4NO+cZ6vrbXBw8HDz9HAtbGzt7u4u7fDtbOQ" +
            "CQAAABYWNV2xtc3Zyq6Of080JBIACQAJAAolHiBw1d7r//////XizbGFZ0o2EgAACgklhLXr//////////////XNpX9vPxIJ" +
            "Jhx/t+T////////29vf////226iaYhoAJVS81Pb/////7eXl2+Xu////98vAiE0ZNHvL9v////W3TyohNEeGye7//+7es3Uc" +
            "O5nj9f//7cAjAAkJGho9guP2//b2vHYqYMLs9v/12nsqCQAACREqa9Lk9/b20W0rY8bg6uvjrEMAEQAACRErVs/u9v//zX8Z" +
            "Wq23yNDDbBkAAAAAAAkyXdLu9v//wFwZJGJXZGBfMgkACQkJCQA3gtHu9v/1v0UZIRskJCojCQAJCREhEUd9yeTt///NfhsA" +
            "EQkAAAAAAAkRM1Zdb6nL4/bu9tvCSBEAAAAAAAARCREkhMnU3OX29vbt459TIwAAAAkRGQgJCREqnuTs7fb2///+xWs2GggA" +
            "FAoKCgAUEwkcZNf19vb/////0IBaNiEACgAKAAAUChMceMXh4vX08////7eTfz0JEwAAAAAKExwTSX2akKHG3ur1//b2qG0j" +
            "CRMTHCYTCgAUFCZDNFBrqOH09P/1y68sLT8tNkg0AAAAABMAABwwTcnz8///9MVoTlRfUUFRLRsTGgAJAAkTHZv09P///+uL" +
            "s8fHt7CUXTYJAAASCQAKFHPe9P///+mhvt/f09eydjsZAAAACRETHl3Z9f///+mIueXt9vfLhkgaCQAAAAkJI3Lk9v///+Gb" +
            "pO3t9/flrF8kIwkAABEIIbvl/////+GLg9Lu9v/2y5NeJhwJCBEqb9zt////9bZrdKXb7Pb//8efWTYrIz6n1fb/////6qRJ" +
            "SHCr7PX1////9uTj5Pb2////////xW8lGj9xxdn2/////////////////+zNlkgbCR06eoLR9v//////////////7ceQQRsa" +
            "AAAbJD+FleT////////09NXAjlEuEgAACQkJCQBDPFJnwtXX1OHOlWZeQQoAAAAAAAgPAAAAAAAABwgWDx9ggXZ+dVcmDwAI" +
            "BwAADw8ABwAHAA8PJXy6yNjZupAvAAAAAAAAAAAPBwAACBcmZL7p+PDw06NDAAAAAAAHAAgIEAAACBdXsPf49/Dw2qZDDw8A" +
            "AAAAAA8PAAgACEeg7///9/fu4LpDAAAABwAACBAQAAgWQ4/o////+Pfw2rQ0CAgIBwAHAA8ICA8ydun///////f337hDFhAA" +
            "HQAAAAgICBdh2Pj///////fu5rg0CAAAAAgAAAgQGFSy9///+Pfw///u5cI0BwAAAAAQCAgQI5Dt///3xLjn9//27b8xCAAP" +
            "AAAXAAgIYd3///++WWvm9///7bAWAAAOCAgABw80tP///9VoGE3k9///56smGAAIDwAIDx66+P//7oI6GFvc9///7qsqCAAI" +
            "ABETNH7v////o04JAGbc7///96svAAAIEAkaV+T///+ubBoAE3bU7v//97UmCAAWGBE0pPb//+x5JAAJCWjU7v//97AeBw8A" +
            "IT2O2f//7IJEEgAACW3a7v//96gZCAgINHnl9//tulseGgAAE0/R7P//9qsgCAAQVL/k9v/npE0gIBAREm3b9v//9q5DIAgA" +
            "lObs9v/Hc1tFO0cxManl9v///+RkSUESru/u9v/l0MzM08zCzuf3//////a/mJR8q+fu9f/////////39//////////27ceo" +
            "qd/u9v/////////////////////27Ne5m9fu9v///////////////////+zs4NfLgrHU5vf39///9f//////////7OLa28Cm" +
            "Tl5vcIhwZFtZbGp3gMb29f//7MmQZW5OJBgIDxcIEAgAAAgYIHfm7vf25ZBMLRMjGAgXEBAIEBkSEQkfJ2/X7//24I4/EgAI" +
            "DwAYCAgRACAICAAYLHPO5/f23oE4IwgQCAgACBAIEAAAAAAYJ2vL4Pfl3Ik5HgAACAgAABAQCAgPCAgIH1vG5ufc34lFDxAI" +
            "CBAAABAPAAcACAAHDjqbxsvJvolWEAgIAAgQI3yrwMKpqa6mppuopq6+vrq3mVIaCAkRP5zC1NrN5uPk4/Xr7uXl5ubSnUkq" +
            "CBESUZ3l9/f29v///////+7u7u7bvmQrERkjarT3////////////////9u7Nrm0REAkZhML////37vb/9vb29vbk5c2xikAa" +
            "ABM2n8v//+zerpuAb3B4gHiJhYBvJyUkCQkkqdT//+GVWDArJBkZGSohIQgaERITCQlVte7//+J9Kx0SGQkAAAAAAAAJEgkS" +
            "HRNmwfX/9tl9FQkSERsjGhEJERAIGQkAExR10P///+GULhoZGTIjJBERESMSGxEIHSWr4////9eOST9adKKhjkk0Ky02ExEA" +
            "CT/N9v///9KSm83U5e7k7dLJqjYrKhEYAGL2//////b/5Pb3///////k0stxKxgQCWPp////9PX/9/b///f////37eXCaSoI" +
            "EmHa6/X1///217yrm7bO7//29/b2ulIYCoLN4Or//+urg0YyO09vrvX/9v/126gQCYa10tvhz5FKODQjKBojY9ns9v/25L4a" +
            "AE1iYmhwh1ErCQkQEBgjK6Tk9v//7tU1MEE9NEVDPS0RAAkJCREhGnvJ7v//9+ZfGiEZIRkREQAACAkAAAAkK0Ks9v//9u15" +
            "CQARERkAABEAEQkAAAAbJEmb7f//9faLGhoSGRkRAAkJCAkJCQkKG06u7P//9u6GTnmCh5R6MyEaAAkRERIbEk6G5P//9uaJ" +
            "jbzEwMC0eTkZCQkJABMcFVKs9v/25uBpltXl7u/mtkMREQkRJBwUQXfX9f/t1bZnf7za7u7/95o3GxEcOCY8dsXs9fXsyZVJ" +
            "WbTk7u73/9qTbVRfamuOx+Ps9fXjwHs9N5vN9/b1///swq7Q18/c3OP29s+8l0NBEEmp2+319f//////9ezl5ubu3qyBSCUc" +
            "ADJUncLa7Pb////27u7v5ubetG4/HBwJAAgqPWC7wtH19fX19u7m396KbUsjKxwAAAAQECMyP2yAq9rc29yzc0w2GyQqGxwA" +
            "BgANBgANICFLc32gnqCWhlYnGgAADQ0HDA0GEiE2RYqiyM3Z09POxrunbTYlGQ0HAAAGIDB6tMLk+fn5+fn57eHbyJNcNA4G" +
            "Ew0pS3fX6vj4+f//+f/5+fnl5buIUykaDRNBesf4//jx+fPawcTm8/Lz5+C4kWQnFylrxer/+PHr0XM4Ljtytdzm5uXfonY0" +
            "Ej5+0v//+PnAZQ0MFxgZZLvX3+3XvppCGV+z8v/5+M1mEw0ADRgjLnep0tLPxZphGnHO8///859KGQAGDQYSGSZcgo+FfmIr" +
            "Q6ft+f//5YMxGRkUDQ0NDigaJycgHx8wXsny+f//3WgTH0FJT01qQjYsHw0GBxMNauzy////0G1FXKesvMe4x6OFdTEaJxMG" +
            "g/Ly///5yZOXtt7l6+nw6OLVtIZUExMTnvL4////39LW6ePp6enq8fj58tyTVhoNr/L5////+OPw+OPCxs7c6vj/+PLZo1IA" +
            "tfL4////8fHwtYx8g4OTzeP4+fjyvZoZq/j4////+Oq0h0Y9OCccdd////n54K9Eu/j4////8M2bLSMaJg0NOpzb///58t9j" +
            "z/H4////8bRJGhgADAYMH3K98v//+extvPH4////4KYsBwYAAAYGH1SW7P////iLpvH5///x15MZEgANBgYNElCV7f////+V" +
            "duz4///yvXMfGRQAABMNGT+k6/////+pbNX4///yu5ITEwcHDQ0ODUeX8v//+OugRr7x//j/2aQqFBQOAA4HHHHD8v//+N99" +
            "NJri//n/8s5bKyIHABoUFXvR+P//8cttKGLH3fj4+OmgVRoADQ0qS8vh+P/437NBFDWL1vH4//nysoM5Qk51vOTw+P/yvm4p" +
            "DS1dvtrx+P//+ebl49nm8vn5/+vgqVkwBycqYKbb6/L5///4+f/////x+dytfywfExMVPVW70d/z+fn/////8vLt561oQRkT" +
            "BxQTJ0lNhrrQ4Ozt7O3t4Nm9nk4mKg0GABMTBhkZK0RmpL3P0My3j00+LxcXDAwGbJOatbPCz9HPzc/Xy8q9w8bFwrqro3tb" +
            "h7DL5ubs8vj4+P////n///Lx6+TixZ5gmbnV7PP////////////////5+PHr0rBtmrza+P////////////////////jx2rZ3" +
            "d77K6fH///n4+fPt7fL4+PL///n52MmBYZij0M3NycnL0sjIycbE19v////z2MRIGRohMT8uLSsxOTotLjJMj/j///nhuVQT" +
            "BgYNFA4AAAAGDBkaDRRAqfj//+21UB8NBgAGDRMHDQ0NBh8fGTKc3vj4+cZnJBIGAAwABgYAABMaDRQOIXHN+f/52GUgEgYG" +
            "AAAGBgYMBg0NBgAUSsvy+fnsni0fEw0TBgwAAAAAAAAHDQ1qtfD4/+nAZBgGGA0GAAAABgYGAAAADSuW2/H//+l4KBIMEgwM" +
            "CwYGABIABg0AGm3e8f//+Ks3FgAUBhIMAAASBg0MDBMTRI7l8///6YokBwcWDQ0GBgYGAAYGAA0Scdjy///4t1IiBwAHDxwf" +
            "DAYMBgYNBwZKleb////4mjQHDQAHDhQUBwYGAAANDBlRrez///jrXwwMBgwTAAAABwAAEhMZEkSe4/j///iwPB4GAAwAAAYH" +
            "Ew0GBgYYH0Cp6/////GfExkMDAYGBgYSAAYAAAYSGGHs+P///+paBgAAAAAGDAYABgAGBgAGNp3z////99MhAAAAAAAABgYA" +
            "ABMNEgYTTaf5/////6sUAAAAAAAGBgAGDRMGBgYlZ834///46WEZAAYGDQcHAA0SBgcNAAA/luH3///32TYTAAYAAA0ABgYA" +
            "DRMGBg1Vrvj////xzUcUAA0ABw0GBwcNDgAABg1rx/j////quD0UBwANBgAABgYGBwAGGSGA3Pj///jmoDkUBgAGDQAAAAYA" +
            "BwAUDkGV4vj///nflDIeBgYAAAAGAAYGDgcVFUu56/j///jQajcMBgAGAAAABhMNAA4HGVrG5+z5+fKzZC4LBgwAAAYGEhgS" +
            "DQAGDT6dp63AwsmPRR0MAAAAAAAABgwGAAAHAAAPSFB4nZ2gsKCofHNPJggACAgIAAAAByR5nMLG0O3l7Nzh4c59akMXCBYO" +
            "AAAlPZ+25/D3///////47+fmnIFZMh0OCBhYkcv3//////bu9/fv7/fn5rWQczcIDymJyvf3///32sCwrbzU5u739uPak1QP" +
            "LFm45////9erejdBQT9mjuD39v/ny3MnLpDO7v//4KlULgAPDw83W5bf///u3p4jP6ne9v//2HEsCAAABwcIJ2i8////25pW" +
            "Q7bm9v//yk4IFg8ABwgAHmS6////4IxKN53n9//3vFkICAAQCAgPHmjE////4YseL53X9///2IUgEBcPCBAWJX7T///34HAW" +
            "GD3C6P//57RpPC8gETEvZJjp///vv0gOCD2GwO///9mkjURMPVKKiuH//+bAbyQWBypRisf////lzrqupLbe7+//7r16Sg8H" +
            "DhYsWZvl//////f/9+/t9vb/46pjEAgPCBg1b8f39v////f39v/39v//4KpcHxgREDuVwunw8fHn5+fY2Nnh9/f/7+W8ezsg" +
            "LHSu2PD48OnYn2Rze5Wgs9f//+7ovncvbrDR8O/v7sJXPStGOzVWb6bV9v/357BXdtzn//fv0GAvGBYPDxAoKHi+4ff//+aX" +
            "pOT2/+/YsTcPDwAIEA8WHmOr3/f//9ylt//29u/KhQ8ADw8HFg8IJS614PD2/9Wbyfb39/C2gSYHFxcICA8HJDmFyO///9ib" +
            "wu739+64ejoACAgICBAQJkym0+7/99+Fve/v7ezNnEYeFxYHFg8XNV2Z2ff/57pxj9fu7+ffvqEwHQ4HDwcsUpm+9///2K5v" +
            "YK7m7u7v58qZWEYrLD9wrsT3///XwIVMXnO84O/u7u/fzsSrs77l7vb//+DAeWMgIU58uOfu9vfv7/f3///////w6KtuTzUe" +
            "GDI9UKvE4PD39vf3////+ODYiXNMJRcWICEoPV9kjqPe5+Dcy8SxfWhcUiwOFQ8HABEaKDs5MlVwaXldYlBGOD0sFRUOBwgA" +
            "CQAKCgoKIGCVsbKyuaeqnlo8KCgKFQoACgoKHSdrl9Xi6/T06Ov01a+VSSoLAAAJChMwXKXD7P//////9fT19dTJr3RaFBMK" +
            "Cipsss31///////z8/T19f/pya94KxUKKkeV4PT/////9eDZ2ePh4fX/59K7XzQUK4y43fP///TehF5QTkeH1Oj///XgoFcf" +
            "VcHp/////9WMMBMKAApOfdT////164QXcb70////9KhQCgAKCgoLJ6Tr////6oYhgdT0////wJIVFQoUFAALC3Lr////6rYp" +
            "m+Dz////tFMTAAoUKAAeFErg9f//9MtLpfT////qoTAcHRQKCwAVFTas6v///+B2q/X////qtUwoFAALCwAAHzq49P///+uW" +
            "p/X////pvUwVCgAAAAAAC4fJ//////SykOn/////3WMWCgAACwAWLJLe//////Sveej/////8rlMHwoXGAwXWrP1//////Sz" +
            "U7fy////9OuLTCtMQUFnzeD/////9enFL3jS9P////TexpKXm8DV3vT0////9OnJFkGl5/P////0///z8+re6PP/9f//6ezN" +
            "FiFerMv08/////Tz5+ngy7TZ4f//9fXfFwsrRIm22NrY2Mi+vr66eX6+3v//9fXMCiELHjQ7ZJ2/pquzooRXNmS72v//9Omm" +
            "ExMdEy4UFkEvOUE0PDIeKGCh9f//8+ZaCSUyMB8fKEkYGCEeExwUFJDB9P//6MYvMIKHeJNuYh8VIQoLAAAKOpvX////3ZIq" +
            "RLjs4vTokUkUAAAACgAfQbD/9PPnu4AfQ7vp///1y4I1FRYKCipNuer///XBhzUeMK3e9f///+B8NkFQZWvJ9f///+nLcQoA" +
            "IX7L6/X///Tqy7CkvsPp//X/9NWQMgAAFD6T2eH1//////P09P//9fX11WssHwAACiZGicPs9fX09P/////q6+rBcTMmCgAU" +
            "ABMTOEK24enr7ODp3uDe151SNDAKCgkAAAAAAAo8SnCku8XBvrJnODYWChwJCQAA"
    }
}
