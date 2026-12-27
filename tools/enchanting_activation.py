"""Exact activation boundary; preserve legacy IDs without reactivating Economy."""
import json
from pathlib import Path
MIXIN = "tyr_progression_enchanting.mixins.json"
RECIPE = "data/tmm_economy/recipe/arcane_discrimination.json"
LANG = "assets/tmm_economy/lang/en_us.json"
PREFIX = "io/github/heatwaveqc/tyr/progression/enchanting/"
EXPECTED = {"TemptationMixin","CapturingMixin","ApothicTechniqueMixin","ApothicBoonMixin",
            "ApothicPersonalFilterMixin","EidolonPersonalFilterMixin","PortableEnchantingOpenMixin",
            "PortableEnchantingLegacyMenuMixin","PortableEnchantingLegacyBooksMixin","PortableAnvilOpenMixin"}
def verify_enchanting_archive(z, meta):
    assert sum(x.get("config")==MIXIN for x in meta.get("mixins",[])) == 1
    config=json.loads(z.read(MIXIN))
    assert set(config["mixins"])==EXPECTED and len(config["mixins"])==len(EXPECTED)
    assert config["package"]=="io.github.heatwaveqc.tyr.progression.enchanting.mixin"
    assert config["plugin"]==config["package"]+".ProgressionEnchantingMixinPlugin"
    assert config["required"] and config["injectors"]["defaultRequire"]==1
    for name in EXPECTED|{"ProgressionEnchantingMixinPlugin"}:
        assert PREFIX+"mixin/"+name+".class" in z.namelist()
    for name in ("EnchantingModule","EnchantingRecipeCondition"):
        assert PREFIX+name+".class" in z.namelist()
    recipe=json.loads(z.read(RECIPE))
    conditions=recipe["neoforge:conditions"]
    assert {c["modid"] for c in conditions if c["type"]=="neoforge:mod_loaded"}=={"apotheosis","apothic_enchanting","improvableskills"}
    assert sum(c["type"]=="tyr_progression:enchanting_available" for c in conditions)==1
    assert recipe["result"]["components"]["improvableskills:stored_ability"]["ability"]=="tmm_economy:arcane_discrimination"
    assert "menu.tmm_economy.arcane_discrimination" in json.loads(z.read(LANG))
    print("PASS enchanting activation archive: reviewed unique mixins, legacy recipe and language, exact provider condition")
