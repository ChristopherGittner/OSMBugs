package org.gittner.osmbugs.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.gittner.osmbugs.R

/**
 * The error types known to Keepright.
 * @param number The number Keepright uses for this type. It is also part of the settings key
 */
@Suppress("EnumEntryName")
enum class KeeprightType(
    val number: Int,
    @param:StringRes val title: Int,
    @param:DrawableRes val icon: Int,
    val enabledByDefault: Boolean = true
) {
    _30(30, R.string.keepright_error_title_30, R.drawable.keepright_zap_30),
    _40(40, R.string.keepright_error_title_40, R.drawable.keepright_zap_40),
    _50(50, R.string.keepright_error_title_50, R.drawable.keepright_zap_50),
    _70(70, R.string.keepright_error_title_70, R.drawable.keepright_zap_70),
    _90(90, R.string.keepright_error_title_90, R.drawable.keepright_zap_90),
    _100(100, R.string.keepright_error_title_100, R.drawable.keepright_zap_100),
    _110(110, R.string.keepright_error_title_110, R.drawable.keepright_zap_110),
    _120(120, R.string.keepright_error_title_120, R.drawable.keepright_zap_120),
    _130(130, R.string.keepright_error_title_130, R.drawable.keepright_zap_130),
    _150(150, R.string.keepright_error_title_150, R.drawable.keepright_zap_150),
    _160(160, R.string.keepright_error_title_160, R.drawable.keepright_zap_160),
    _170(170, R.string.keepright_error_title_170, R.drawable.keepright_zap_170),
    _180(180, R.string.keepright_error_title_180, R.drawable.keepright_zap_180),
    _191(191, R.string.keepright_error_title_191, R.drawable.keepright_zap_190),
    _192(192, R.string.keepright_error_title_192, R.drawable.keepright_zap_190),
    _193(193, R.string.keepright_error_title_193, R.drawable.keepright_zap_190),
    _194(194, R.string.keepright_error_title_194, R.drawable.keepright_zap_190),
    _195(195, R.string.keepright_error_title_195, R.drawable.keepright_zap_190),
    _196(196, R.string.keepright_error_title_196, R.drawable.keepright_zap_190),
    _197(197, R.string.keepright_error_title_197, R.drawable.keepright_zap_190),
    _198(198, R.string.keepright_error_title_198, R.drawable.keepright_zap_190),
    _201(201, R.string.keepright_error_title_201, R.drawable.keepright_zap_200),
    _202(202, R.string.keepright_error_title_202, R.drawable.keepright_zap_200),
    _203(203, R.string.keepright_error_title_203, R.drawable.keepright_zap_200),
    _204(204, R.string.keepright_error_title_204, R.drawable.keepright_zap_200),
    _205(205, R.string.keepright_error_title_205, R.drawable.keepright_zap_200),
    _206(206, R.string.keepright_error_title_206, R.drawable.keepright_zap_200),
    _207(207, R.string.keepright_error_title_207, R.drawable.keepright_zap_200),
    _208(208, R.string.keepright_error_title_208, R.drawable.keepright_zap_200),
    _210(210, R.string.keepright_error_title_210, R.drawable.keepright_zap_210),
    _220(220, R.string.keepright_error_title_220, R.drawable.keepright_zap_220),
    _231(231, R.string.keepright_error_title_231, R.drawable.keepright_zap_220),
    _232(232, R.string.keepright_error_title_232, R.drawable.keepright_zap_220),
    _270(270, R.string.keepright_error_title_270, R.drawable.keepright_zap_270),
    _281(281, R.string.keepright_error_title_281, R.drawable.keepright_zap_280),
    _282(282, R.string.keepright_error_title_282, R.drawable.keepright_zap_280),
    _283(283, R.string.keepright_error_title_283, R.drawable.keepright_zap_280),
    _284(284, R.string.keepright_error_title_284, R.drawable.keepright_zap_280),
    _285(285, R.string.keepright_error_title_285, R.drawable.keepright_zap_280),
    _291(291, R.string.keepright_error_title_291, R.drawable.keepright_zap_290),
    _292(292, R.string.keepright_error_title_292, R.drawable.keepright_zap_290),
    _293(293, R.string.keepright_error_title_293, R.drawable.keepright_zap_290),
    _294(294, R.string.keepright_error_title_294, R.drawable.keepright_zap_290),
    _295(295, R.string.keepright_error_title_295, R.drawable.keepright_zap_290),
    _296(296, R.string.keepright_error_title_296, R.drawable.keepright_zap_290),
    _297(297, R.string.keepright_error_title_297, R.drawable.keepright_zap_290),
    _298(298, R.string.keepright_error_title_298, R.drawable.keepright_zap_290),
    _311(311, R.string.keepright_error_title_311, R.drawable.keepright_zap_310),
    _312(312, R.string.keepright_error_title_312, R.drawable.keepright_zap_310),
    _313(313, R.string.keepright_error_title_313, R.drawable.keepright_zap_310),
    _320(320, R.string.keepright_error_title_320, R.drawable.keepright_zap_320),
    _350(350, R.string.keepright_error_title_350, R.drawable.keepright_zap_350),
    _370(370, R.string.keepright_error_title_370, R.drawable.keepright_zap_370),
    _380(380, R.string.keepright_error_title_380, R.drawable.keepright_zap_380),
    _401(401, R.string.keepright_error_title_401, R.drawable.keepright_zap_400),
    _402(402, R.string.keepright_error_title_402, R.drawable.keepright_zap_400),
    _411(411, R.string.keepright_error_title_411, R.drawable.keepright_zap_410),
    _412(412, R.string.keepright_error_title_412, R.drawable.keepright_zap_410),
    _413(413, R.string.keepright_error_title_413, R.drawable.keepright_zap_410),
    _20(20, R.string.keepright_error_title_20, R.drawable.keepright_zap_20, false),
    _60(60, R.string.keepright_error_title_60, R.drawable.keepright_zap_60, false),
    _300(300, R.string.keepright_error_title_300, R.drawable.keepright_zap_300, false),
    _360(360, R.string.keepright_error_title_360, R.drawable.keepright_zap_360, false),
    _390(390, R.string.keepright_error_title_390, R.drawable.keepright_zap_390, false);

    companion object {
        /** Keepright groups types in tens. A number that is not listed itself belongs to a type of the same group. */
        fun byNumber(number: Int): KeeprightType? =
            entries.find { it.number == number }
                ?: entries.find { it.number == number / 10 * 10 }
                ?: entries.find { it.number / 10 == number / 10 }
    }
}
