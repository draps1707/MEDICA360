package com.medica360.app

import com.medica360.app.calc.ClinicalCalculators
import com.medica360.app.data.InfusionConfig
import com.medica360.app.data.InfusionDilution
import com.medica360.app.data.PediatricDosing
import com.medica360.app.data.SyrupStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClinicalCalculatorsTest {

    @Test
    fun testPediatricDoseAndSyrupMl() {
        val paracetamol = PediatricDosing(
            ruleText = "15 mg/kg/dose q6h (60 mg/kg/day)",
            mgPerKgPerDayMin = 60.0,
            mgPerKgPerDayMax = 60.0,
            dosesPerDay = 4,
            maxSingleDoseMg = 1000.0,
            maxDailyDoseMg = 4000.0,
            syrups = listOf(SyrupStrength("250 mg / 5 mL", 50.0))
        )
        // 20 kg child -> 1200 mg/day -> 300 mg/dose -> 6.0 mL of 250mg/5mL
        val res = ClinicalCalculators.calculatePediatricDose(20.0, paracetamol)
        assertEquals(300.0, res.singleMinMg, 0.01)
        assertFalse(res.cappedAtAdultMax)
        assertEquals("6 mL / dose", res.syrupVolumes.first().second)

        // 80 kg adolescent -> hits 4000 mg/day adult cap
        val cappedRes = ClinicalCalculators.calculatePediatricDose(80.0, paracetamol)
        assertTrue(cappedRes.cappedAtAdultMax)
        assertEquals(1000.0, cappedRes.singleMaxMg, 0.01)
    }

    @Test
    fun testDobutamineInfusionMicrodrops() {
        val config = InfusionConfig(
            whenToGive = "Cardiogenic shock",
            whereToGive = "Central line preferred",
            ampouleInfo = "250 mg / 5 mL",
            doseUnit = "mcg/kg/min",
            doseMin = 2.0,
            doseMax = 20.0,
            defaultDose = 5.0,
            dilutions = listOf(InfusionDilution("250 mg in 250 mL NS (1000 mcg/mL)", 250.0, 250.0, 1000.0))
        )
        // 60 kg at 5 mcg/kg/min -> 300 mcg/min -> 18,000 mcg/hr -> 18 mL/hr = 18 microdrops/min
        val rate = ClinicalCalculators.calculateInfusionRate(config, config.dilutions.first(), 60.0, 5.0)
        assertEquals(18.0, rate.mlPerHour, 0.01)
        assertEquals(18.0, rate.microDropsPerMin, 0.01)
        assertEquals(4.5, rate.macro15DropsPerMin, 0.01)
        assertEquals(6.0, rate.macro20DropsPerMin, 0.01)
    }

    @Test
    fun testHollidaySegarAndBottles() {
        // 25 kg child -> 1000 + 500 + 5*20 = 1600 mL/day
        val daily = ClinicalCalculators.hollidaySegarDailyMl(25.0)
        assertEquals(1600.0, daily, 0.01)
        val rates = ClinicalCalculators.calculateFluidRatesFromDailyMl(daily)
        assertEquals(3.2, rates.bottles500MlPerDay, 0.01)
        assertEquals(66.67, rates.mlPerHour, 0.05)
    }

    @Test
    fun testCkdEpiAndCockcroftGault() {
        val egfr = ClinicalCalculators.ckdEpi2021(60.0, 1.2, false)
        assertTrue(egfr.applyCrCl!! in 60.0..75.0)
        val cg = ClinicalCalculators.cockcroftGault(60.0, 72.0, 1.0, false)
        assertEquals(80.0, cg.applyCrCl!!, 0.01)
    }

    @Test
    fun testNtepTbWeightBand() {
        val (band, _) = ClinicalCalculators.ntepTbWeightBandTablets(58.0)
        assertTrue(band.contains("4 Tablets"))
    }

    @Test
    fun testSteroidEquivalence() {
        // Hydrocortisone 100 mg = Prednisolone 25 mg = Methylpred 20 mg = Dexa 3.75 mg
        val conv = ClinicalCalculators.convertSteroid(0, 100.0)
        assertEquals("25 mg", conv[1].second)
        assertEquals("20 mg", conv[2].second)
        assertEquals("3.75 mg", conv[3].second)
    }
}
