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
        val res = ClinicalCalculators.calculatePediatricDose(20.0, paracetamol)
        assertEquals(300.0, res.singleMinMg, 0.01)
        assertFalse(res.cappedAtAdultMax)
        assertEquals("6 mL / dose", res.syrupVolumes.first().second)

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
        val rate = ClinicalCalculators.calculateInfusionRate(config, config.dilutions.first(), 60.0, 5.0)
        assertEquals(18.0, rate.mlPerHour, 0.01)
        assertEquals(18.0, rate.microDropsPerMin, 0.01)
        assertEquals(4.5, rate.macro15DropsPerMin, 0.01)
        assertEquals(6.0, rate.macro20DropsPerMin, 0.01)
    }

    @Test
    fun testHollidaySegarAndBottles() {
        val daily = ClinicalCalculators.hollidaySegarDailyMl(25.0)
        assertEquals(1600.0, daily, 0.01)
        val rates = ClinicalCalculators.calculateFluidRatesFromDailyMl(daily)
        assertEquals(3.2, rates.bottles500MlPerDay, 0.01)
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
        val conv = ClinicalCalculators.convertSteroid(0, 100.0)
        assertEquals("25 mg", conv[1].second)
        assertEquals("20 mg", conv[2].second)
        assertEquals("3.75 mg", conv[3].second)
    }

    @Test
    fun testAbgWintersFormula() {
        // Metabolic acidosis: pH 7.25, HCO3 12 -> Winter's expected pCO2 = 1.5*12 + 8 = 26 ± 2
        val comp = ClinicalCalculators.interpretAbg(7.25, 26.0, 12.0)
        assertTrue(comp.interpretation.contains("Primary Metabolic Acidosis"))
        assertTrue(comp.nextAction.contains("Appropriate respiratory compensation"))
    }

    @Test
    fun testPediatricResusAndNacBags() {
        val tape = ClinicalCalculators.pediatricResusTape(20.0, 6.0)
        assertEquals("400 mL NS/RL (20 mL/kg)", tape.fluidBolusMl)
        assertEquals("40 J (2 J/kg)", tape.defibFirstJ)
        assertEquals("2 mg IV (max 4 mg)", tape.lorazepamSeizureMg)

        val nac = ClinicalCalculators.paracetamolNacBags(60.0)
        assertTrue(nac.bag1.contains("9000 mg"))
        assertTrue(nac.bag2.contains("3000 mg"))
        assertTrue(nac.bag3.contains("6000 mg"))
    }

    @Test
    fun testApgarAndFreeWaterDeficit() {
        val apgar = ClinicalCalculators.apgarScore(2, 2, 2, 2, 1)
        assertEquals("APGAR 9 / 10", apgar.scoreText)
        assertEquals("LOW", apgar.riskLevel)

        val fwd = ClinicalCalculators.freeWaterDeficit(70.0, 154.0, 0.6)
        // 0.6 * 70 * (154/140 - 1) = 42 * 0.1 = 4.2 L
        assertTrue(fwd.scoreText.contains("4.2 Liters"))
    }

    @Test
    fun testPediatricAgeWeightEstimator() {
        // 8-month infant: (8+9)/2 = 8.5 kg
        assertEquals(8.5, ClinicalCalculators.estimateWeightFromMonths(8.0), 0.01)
        // 3-year child: 3*2 + 8 = 14 kg
        assertEquals(14.0, ClinicalCalculators.estimateWeightFromYears(3.0), 0.01)
        // 8-year child: 8*3 + 7 = 31 kg
        assertEquals(31.0, ClinicalCalculators.estimateWeightFromYears(8.0), 0.01)
    }

    @Test
    fun testV20OsmolarGapFenaPhenytoinAndPlanC() {
        val og = ClinicalCalculators.osmolarGap(325.0, 140.0, 90.0, 14.0)
        // Calc = 280 + 5 + 5 = 290 -> Gap = 35
        assertEquals("HIGH", og.riskLevel)

        val fena = ClinicalCalculators.fenaAndFeurea(10.0, 140.0, 100.0, 2.0)
        // (10*2)/(140*100)*100 = 0.14%
        assertEquals("LOW", fena.riskLevel)

        val phen = ClinicalCalculators.correctedPhenytoin(8.0, 2.0, false)
        // 8 / (0.2*2 + 0.1) = 8 / 0.5 = 16.0
        assertEquals("Corrected 16 mcg/mL", phen.scoreText)

        val (pb, pc) = ClinicalCalculators.pediatricDehydrationPlan(10.0, false)
        assertTrue(pb.contains("750 mL"))
        assertTrue(pc.contains("300 mL"))
    }
}
