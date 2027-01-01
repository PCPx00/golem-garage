"""Job experience (0.36): levels, rewards and masteries, in all four languages. Adds to workshop.py's table."""
from workshop import A, t

S = "golemgarage.skill."
for i, n in enumerate((("Beginner", "Principiante", "Anfänger", "新手"), ("Apprentice", "Aprendiz", "Lehrling", "学徒"), ("Skilled", "Hábil", "Geübt", "熟练"),
                       ("Expert", "Experto", "Experte", "专家"), ("Master", "Maestro", "Meister", "大师"))):
    t(S + "level.%d" % i, *n)
TRADES = {"follow": ("Bodyguard", "Guardaespaldas", "Leibwächter", "保镖"), "guard": ("Guard", "Guardia", "Wächter", "守卫"),
          "farm": ("Farmer", "Granjero", "Bauer", "农夫"), "haul": ("Hauler", "Transportista", "Träger", "搬运工"),
          "fish": ("Fisher", "Pescador", "Fischer", "渔夫"), "bees": ("Beekeeper", "Apicultor", "Imker", "养蜂人"),
          "trade": ("Trader", "Comerciante", "Händler", "商人"), "medic": ("Medic", "Médico", "Sanitäter", "医师")}
for k, n in TRADES.items():
    t(S + k, *n)
t(S + "up", "%1$s is getting better: %2$s %3$s", "%1$s mejora: %3$s, %2$s", "%1$s wird besser: %3$s, %2$s", "%1$s 的技艺提升了：%2$s%3$s")
t(S + "all", "%s has mastered every job there is!", "¡%s domina todos los trabajos que existen!", "%s beherrscht jede Aufgabe, die es gibt!", "%s 精通了所有工作！")
t(S + "medal", "Master of every job", "Maestro de todos los trabajos", "Meister aller Aufgaben", "精通所有工作")
t(S + "rating", "%s, %s / %s", "%s, %s / %s", "%s, %s / %s", "%s，%s / %s")
t(S + "masteries", "Jobs mastered: %s of %s", "Trabajos dominados: %s de %s", "Gemeisterte Aufgaben: %s von %s", "已精通的工作：%s / %s")
t(S + "faster", "Works %s%% faster", "Trabaja un %s%% más rápido", "Arbeitet %s%% schneller", "工作速度提高 %s%%")

t(S + "next", "At %s:", "Como %s:", "Als %s:", "达到%s时：")


def perk(job, now, later):
    t(S + job + ".perk", *now)
    t(S + job + ".perk.later", *later)


perk("follow", ("Hits %s%% harder and takes %s%% less damage", "Golpea un %s%% más fuerte y recibe un %s%% menos de daño",
                "Schlägt %s%% härter zu und nimmt %s%% weniger Schaden", "攻击提高 %s%%，受到的伤害减少 %s%%"),
     ("Master: you take less damage while it fights beside you", "Maestro: recibes menos daño mientras lucha a tu lado",
      "Meister: Du nimmst weniger Schaden, solange er neben dir kämpft", "大师：它在你身边战斗时，你受到的伤害减少"))
perk("guard", ("Hits %s%% harder and sees %s blocks further", "Golpea un %s%% más fuerte y ve %s bloques más lejos",
               "Schlägt %s%% härter zu und sieht %s Blöcke weiter", "攻击提高 %s%%，视野增加 %s 格"),
     ("Master: heals itself between fights", "Maestro: se cura solo entre combates", "Meister: heilt sich zwischen den Kämpfen selbst", "大师：战斗间隙自行恢复"))
perk("farm", ("%s%% chance of an extra crop", "%s%% de probabilidad de una cosecha extra", "%s%% Chance auf eine Extra-Ernte", "%s%% 几率多收一份作物"),
     ("Skilled: harvests all around. Expert: helps young crops grow. Master: reaches further with scythes",
      "Hábil: cosecha a su alrededor. Experto: ayuda a crecer los cultivos. Maestro: llega más lejos con guadañas",
      "Geübt: erntet ringsum. Experte: lässt junge Pflanzen wachsen. Meister: reicht mit Sensen weiter",
      "熟练：收割周围一圈。专家：催熟幼苗。大师：镰刀范围更大"))
perk("haul", ("Moves %s stacks at a time", "Mueve %s montones a la vez", "Bewegt %s Stapel auf einmal", "一次搬运 %s 组物品"),
     ("Expert: draws in items lying within 6 blocks", "Experto: atrae objetos a menos de 6 bloques", "Experte: zieht Gegenstände im Umkreis von 6 Blöcken an", "专家：吸引 6 格内的掉落物"))
perk("fish", ("%s%% chance of two catches at once, and better luck", "%s%% de probabilidad de dos capturas a la vez y más suerte",
              "%s%% Chance auf zwei Fänge auf einmal und mehr Glück", "%s%% 几率一次钓上两份，运气也更好"),
     ("Master: no more junk, only fish and treasure", "Maestro: nada de basura, solo peces y tesoros", "Meister: kein Müll mehr, nur Fische und Schätze", "大师：不再钓到垃圾，只有鱼和宝藏"))
perk("bees", ("%s more honeycomb, and a %s%% chance to save the bottle", "%s panales más y un %s%% de probabilidad de no gastar el frasco",
              "%s Honigwaben mehr und %s%% Chance, die Flasche zu sparen", "多收 %s 个蜜脾，%s%% 几率不消耗瓶子"),
     ("Master: takes honey and honeycomb from the same hive", "Maestro: saca miel y panal de la misma colmena", "Meister: holt Honig und Waben aus demselben Stock", "大师：同时收取蜂蜜和蜜脾"))
perk("trade", ("%s%% chance of an extra emerald", "%s%% de probabilidad de una esmeralda extra", "%s%% Chance auf einen Extra-Smaragd", "%s%% 几率多得一颗绿宝石"),
     ("Master: villagers run out of trades less often", "Maestro: los aldeanos agotan sus tratos con menos frecuencia", "Meister: Dorfbewohnern gehen die Angebote seltener aus", "大师：村民的交易更不容易用完"))
perk("medic", ("Repair Kits do %s%% more, with a %s%% chance to keep the kit", "Los kits reparan un %s%% más, con un %s%% de probabilidad de no gastarlos",
               "Reparatursets wirken %s%% stärker, mit %s%% Chance, das Set zu behalten", "维修包效果提高 %s%%，%s%% 几率不消耗"),
     ("Master: patches up every golem within reach at once", "Maestro: repara a la vez a todos los gólems cercanos", "Meister: versorgt alle Golems in Reichweite gleichzeitig", "大师：同时修理身边所有傀儡"))
t("golemgarage.status.tending", "Tending the crops", "Cuidando los cultivos", "Pflegt die Pflanzen", "正在照料作物")
t("golemgarage.diary.master", "They call me a master now. My trade: %s.", "Ahora me llaman maestro. Mi oficio: %s.", "Man nennt mich jetzt Meister. Mein Handwerk: %s.", "大家都叫我大师了。我的本行：%s。")
t("golemgarage.diary.master_all", "There is nothing left I can't do. I checked.", "Ya no hay nada que no sepa hacer. Lo he comprobado.",
  "Es gibt nichts mehr, was ich nicht kann. Ich habe nachgesehen.", "已经没有我不会做的事了。我确认过。")

MASTERS = [
    ("follow", "minecraft:lead", ("Trusted Shadow", "Sombra de confianza", "Treuer Schatten", "忠诚的影子")),
    ("guard", "minecraft:iron_sword", ("None Shall Pass", "Nadie pasará", "Hier kommt keiner durch", "闲人止步")),
    ("farm", "minecraft:wheat", ("Green Thumbs of Steel", "Mano de acero verde", "Grüner Daumen aus Stahl", "钢铁绿手指")),
    ("haul", "minecraft:chest", ("Heavy Lifting", "Carga pesada", "Schwerstarbeit", "负重前行")),
    ("fish", "minecraft:fishing_rod", ("Reel Steel", "Acero y sedal", "Stahl am Haken", "钢铁钓手")),
    ("bees", "minecraft:honey_bottle", ("The Bee's Knees", "Rey de la colmena", "Herr der Bienen", "蜂中之王")),
    ("trade", "minecraft:emerald", ("Art of the Deal", "El arte de vender", "Meister des Handels", "交易的艺术")),
    ("medic", "repair_kit", ("Doctor Bolt", "Doctor Tornillo", "Doktor Schraube", "螺栓医生")),
]
WHAT = {"follow": ("bodyguard", "de guardaespaldas", "Leibwächter", "保镖"), "guard": ("guard", "de guardia", "Wächter", "守卫"), "farm": ("farmer", "de granjero", "Bauer", "农夫"),
        "haul": ("hauler", "de transportista", "Träger", "搬运工"), "fish": ("fisher", "de pescador", "Fischer", "渔夫"), "bees": ("beekeeper", "de apicultor", "Imker", "养蜂人"),
        "trade": ("trader", "de comerciante", "Händler", "商人"), "medic": ("medic", "de médico", "Sanitäter", "医师")}
for job, icon, title in MASTERS:
    t(A + "master_" + job, *title)
    en, es, de, zh = WHAT[job]
    t(A + "master_" + job + ".desc", "Have a golem become a Master %s" % en, "Consigue que un gólem sea maestro en el trabajo %s" % es,
      "Lass einen Golem Meister als %s werden" % de, "让一个傀儡成为大师级%s" % zh)
t(A + "master_all", "Jack of All Trades, Master of All", "Maestro de todo", "Meister in allem", "万事皆通")
t(A + "master_all.desc", "Legendary: have one golem master every single job", "Legendario: consigue que un solo gólem domine todos los trabajos",
  "Legendär: Lass einen einzigen Golem jede Aufgabe meistern", "传奇：让一个傀儡精通所有工作")
