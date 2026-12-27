package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Only active personal gear should get these price reductions. */
class PersonalToolTest {
    @Test void useOnlyRealCodeVariants(){
        assertTrue(MahouDirectActions.codeItem("mahoutsukai:mystic_code"));
        assertTrue(MahouDirectActions.codeItem("mahoutsukai:mystic_code_first_sorcery"));
        assertFalse(MahouDirectActions.codeItem("mahoutsukai:mystic_staff"));
        assertFalse(MahouDirectActions.codeItem("other:mystic_code"));
    }
    @Test void scriptorChecksCasterForVerbalBookAndArtifactActions(){
        String prefix="com.ssblur.scriptor.helpers.targetable.";
        assertTrue(ChantMagic.playerCarrier(prefix+"EntityTargetable"));
        assertTrue(ChantMagic.playerCarrier(prefix+"ItemTargetable"));
        assertTrue(ChantMagic.playerCarrier(prefix+"SpellbookTargetable"));
        assertFalse(ChantMagic.playerCarrier(prefix+"LecternTargetable"));
        assertFalse(ChantMagic.playerCarrier(prefix+"InventoryTargetable"));
    }
    @Test void noPatronDiscountOnPrayerConversionOrCommands(){
        String prefix="alexthw.eidolon_repraised.common.spell.";
        assertTrue(ChantMagic.personal(prefix+"HealSpell"));
        assertTrue(ChantMagic.personal(prefix+"FrostSpell"));
        assertFalse(ChantMagic.personal(prefix+"DarkTouchSpell"));
        assertFalse(ChantMagic.personal(prefix+"PrayerSpell"));
        assertFalse(ChantMagic.personal(prefix+"ExecCommandSpell"));
    }
    @Test void distinguishSpellsFromOwnedPassiveGear(){
        assertTrue(NativePaidSources.Embers.casting("item.CinderStaffItem"));
        assertTrue(NativePaidSources.Embers.casting("item.BlazingRayItem"));
        assertTrue(NativePaidSources.Embers.casting("network.message.MessageCasterOrb"));
        assertFalse(NativePaidSources.Embers.casting("augment.SuperheaterAugment"));
        assertFalse(NativePaidSources.Embers.casting("item.ClockworkToolItem"));
        assertTrue(EvilCraftPaidBlood.spell("org.cyclops.evilcraft.item.ItemNecromancerStaff"));
        assertTrue(EvilCraftPaidBlood.spell("org.cyclops.evilcraft.item.ItemBloodPearlOfTeleportation"));
        assertFalse(EvilCraftPaidBlood.spell("org.cyclops.evilcraft.item.ItemInvigoratingPendant"));
        assertTrue(PastelInkPayments.tool("earth.terrarium.pastel.items.magic_items.RadianceStaffItem"));
        assertFalse(PastelInkPayments.tool("earth.terrarium.pastel.items.magic_items.ampoules.MalachiteGlassAmpouleItem"));
        assertFalse(PastelInkPayments.tool("earth.terrarium.pastel.items.trinkets.PotionPendantItem"));
    }

    @Test void integralDebitsPreservePositiveNativeMinimum(){
        assertEquals(100,MagicSkillMath.reduce(100,0,.95));
        assertEquals(94,MagicSkillMath.reduce(100,.06,.95));
        assertEquals(70,MagicSkillMath.reduce(100,.30,.95));
        assertEquals(1,MagicSkillMath.reduce(1,.95,.95));
        assertEquals(0,MagicSkillMath.reduce(0,.95,.95));
    }
}
