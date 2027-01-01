"""
Assets for 0.35: the repair bay, the car lift, the Fabricator's screen, the Linker as a handheld controller and the
Scrap Run. Text comes in all four languages here; translate() puts the others into tools/golemgen/lang.
"""
import json
import os

from deco import _json

MODID = "golemgarage"
LANGS = ("es_es", "de_de", "zh_cn")
T = {}



def t(key, en, es, de, zh):
    T[key] = (en, es, de, zh)


t("golemgarage.raceway.result_none", "Place %s in %s. No prize this time.", "Puesto %s en %s. Esta vez no hay premio.",
  "Platz %s in %s. Diesmal kein Preis.", "第 %s 名，用时 %s。这次没有奖品。")
t("golemgarage.job.custom.help", "Works by the rules you wrote. Pick a job to stop using them; they're kept.",
  "Trabaja con las reglas que escribiste. Elige un trabajo para dejar de usarlas; se conservan.",
  "Arbeitet nach deinen eigenen Regeln. Wähle eine Aufgabe, um sie abzuschalten; sie bleiben gespeichert.",
  "按照你编写的规则工作。选择一个工作即可停用规则，规则会保留。")
t("jei.golemgarage.info.cub", "A small golem friend. Right-click it with an empty hand to make it stay or follow. Sneak + right-click opens its wardrobe and pockets. Dye it, dress it in outfits, and feed it three golem parts for different slots to grow it into a full golem.",
  "Un pequeño amigo gólem. Haz clic derecho con la mano vacía para que se quede o te siga. Agachado + clic derecho abre su armario y sus bolsillos. Tíñelo, vístelo y dale tres piezas de gólem de ranuras distintas para que crezca.",
  "Ein kleiner Golem-Freund. Rechtsklick mit leerer Hand: bleiben oder folgen. Schleichen + Rechtsklick öffnet Kleiderschrank und Taschen. Färbe ihn, zieh ihn an und gib ihm drei Golemteile für verschiedene Plätze, damit er groß wird.",
  "小小的傀儡伙伴。空手右键让它停留或跟随，潜行右键打开衣橱和口袋。可以染色、换装，喂它三个不同部位的傀儡零件就会长成完整的傀儡。")
t("golemgarage.hint.first_cub", "Cubs collect items around you. Right-click to make one stay, sneak + right-click to open its pockets and wardrobe.",
  "Los cachorros recogen objetos a tu alrededor. Clic derecho para que se quede; agachado + clic derecho para abrir sus bolsillos y su armario.",
  "Jungtiere sammeln Gegenstände um dich herum ein. Rechtsklick: bleiben. Schleichen + Rechtsklick: Taschen und Kleiderschrank.",
  "小傀儡会收集你周围的物品。右键让它停留，潜行右键打开口袋和衣橱。")

A = "advancement.golemgarage."
t(A + "raceway", "Into the Dust",
  "Hacia el polvo",
  "Ab in den Staub",
  "冲进沙尘")
t(A + "raceway.desc", "Take a rival's dare and go to the Scrap Run",
  "Acepta el reto de un rival y ve a la Carrera de Chatarra",
  "Nimm die Herausforderung eines Rivalen an und fahr beim Schrottrennen mit",
  "接受对手的挑战，参加废铁狂奔")
t(A + "car_built", "Built, Not Bought", "Hecho, no comprado", "Selbst gebaut", "亲手打造")
t(A + "car_built.desc", "Build a car piece by piece on a car lift", "Construye un coche pieza a pieza en el elevador",
  "Baue ein Auto Stück für Stück auf der Hebebühne", "在升降台上一件件组装一辆车")

G = "golemgarage."
J = "screen.golemgarage.job."
# ------------------------------------------------------------------ owners, cubs, jobs
t(G + "owner", "Owner: %s", "Dueño: %s", "Besitzer: %s", "主人：%s")
t(G + "cub.staying", "Staying here", "Quieto aquí", "Bleibt hier", "待在这里")
t(G + "msg.cub_stay", "%s stays here. Right-click again to follow, sneak + right-click for pockets.",
  "%s se queda aquí. Clic derecho otra vez para que te siga, agachado + clic derecho para los bolsillos.",
  "%s bleibt hier. Nochmal Rechtsklick: folgen. Schleichen + Rechtsklick: Taschen.", "%s 会待在这里。再次右键让它跟随，潜行右键打开口袋。")
t(G + "msg.cub_follow", "%s follows you again.", "%s te sigue otra vez.", "%s folgt dir wieder.", "%s 又跟着你了。")
t(J + "more", "More options", "Más opciones", "Mehr Optionen", "更多选项")
t(J + "less", "Back", "Atrás", "Zurück", "返回")
t(J + "more.tip", "A few extra switches. The golem keeps its job whatever you set here.",
  "Algunos ajustes más. El gólem conserva su trabajo pongas lo que pongas.",
  "Ein paar weitere Schalter. Der Golem behält seinen Job, egal was du hier einstellst.", "更多开关。无论怎么设置，傀儡都会继续它的工作。")
t(J + "fine_tune", "Edit its rules", "Editar sus reglas", "Regeln bearbeiten", "编辑规则")
t(J + "fine_tune.tip", "For tinkerers: change the steps of this job one by one. It stays on the same job, and you can go back any time.",
  "Para quien le guste trastear: cambia los pasos de este trabajo uno a uno. Sigue en el mismo trabajo y puedes volver cuando quieras.",
  "Für Tüftler: Ändere die Schritte dieses Jobs einzeln. Der Job bleibt derselbe, und du kannst jederzeit zurück.",
  "适合爱折腾的人：逐条修改这项工作的步骤。工作不会改变，随时可以恢复。")
t(J + "own_rules", "Still on this job, with the changes you made.", "Sigue en este trabajo, con tus cambios.",
  "Noch derselbe Job, mit deinen Änderungen.", "仍在做这项工作，使用你修改过的步骤。")
t(J + "normal", "Undo changes", "Deshacer", "Zurücksetzen", "撤销修改")
t(J + "normal.tip", "Does the job the normal way again.", "Vuelve a hacer el trabajo de la forma normal.", "Macht den Job wieder ganz normal.", "恢复正常的工作方式。")
t(J + "rules_on_job", "These are the steps of its job (%s). Change what you like: the golem stays on this job.",
  "Estos son los pasos de su trabajo (%s). Cambia lo que quieras: el gólem sigue en este trabajo.",
  "Das sind die Schritte seines Jobs (%s). Ändere, was du willst: Der Golem bleibt bei diesem Job.", "这是它工作（%s）的步骤。随意修改：傀儡会继续这项工作。")
t(G + "switch.rain", "Stop when it rains", "Parar si llueve", "Pause bei Regen", "下雨时停工")
t(G + "switch.rain.help", "Waits at its dock or its spot until the rain is over.", "Espera en su muelle o en su sitio hasta que escampe.",
  "Wartet an seinem Dock oder Platz, bis der Regen vorbei ist.", "在停靠站或岗位等到雨停。")
t(G + "switch.repair", "Go to the Garage when hurt", "Ir al Taller si está dañado", "Beschädigt zur Garage gehen", "受损时去车库")
t(G + "switch.repair.help", "With a broken part or under 40% health it walks to the nearest Garage and gets in line. The Garage needs ingots or scrap.",
  "Con una pieza rota o menos del 40% de vida va al Taller más cercano y espera su turno. El Taller necesita lingotes o chatarra.",
  "Mit kaputtem Teil oder unter 40 % Leben geht er zur nächsten Garage und stellt sich an. Die Garage braucht Barren oder Schrott.",
  "零件损坏或生命低于40%时，走到最近的车库排队维修。车库需要锭或废料。")
for k, en, es, de, zh in (
        ("when.has_goods", "its pockets hold goods", "lleva mercancía", "es Ware dabeihat", "口袋里有货物"),
        ("when.needs_supplies", "it needs supplies", "necesita suministros", "es Vorräte braucht", "需要补给"),
        ("when.honey_ready", "a hive is full", "una colmena está llena", "ein Bienenstock voll ist", "蜂巢已满"),
        ("when.can_sell", "a villager wants its goods", "un aldeano quiere su mercancía", "ein Dorfbewohner seine Ware will", "有村民想买它的货物"),
        ("do.fetch_supplies", "get supplies from a chest", "coger suministros de un cofre", "Vorräte aus einer Kiste holen", "从箱子取补给")):
    t("rule.golemgarage." + k, en, es, de, zh)
    t("rule.golemgarage." + k.replace(".", "_help.", 1), en[0].upper() + en[1:] + ".", es[0].upper() + es[1:] + ".", de[0].upper() + de[1:] + ".", zh + "。")

# ------------------------------------------------------------------ the workshop
t(G + "tab.repairs", "Repairs", "Reparar", "Reparatur", "维修")
t(G + "tab.cars", "Cars", "Coches", "Autos", "车辆")
t(G + "tab.garage", "Garage", "Taller", "Garage", "车库")
R = G + "repair."
t(R + "title", "Repairs", "Reparaciones", "Reparaturen", "维修")
t(R + "free", "The lift is free", "El elevador está libre", "Die Hebebühne ist frei", "升降台空闲")
t(R + "put_golem", "Worn golem here", "Gólem dañado aquí", "Golem hier rein", "把损坏的傀儡放这里")
t(R + "empty", "Free", "Libre", "Frei", "空位")
t(R + "needs", "Needs %s %s", "Necesita %s de %s", "Braucht %s %s", "需要 %s 个%s")
t(R + "scrap", "or %s Scrap for each one that's missing", "o %s de Chatarra por cada uno que falte", "oder %s Schrott für jeden fehlenden", "每缺一个可用 %s 个废料代替")
t(R + "nothing", "Ready to go", "Listo", "Startklar", "准备就绪")
t(R + "hint", "Ingots or Scrap go below", "Abajo van lingotes o chatarra", "Unten Barren oder Schrott rein",
  "锭或废料放在下面，维修会自动开始。")
t(R + "supplies.tip", "Put in the ingots each part is made of. Chests within %s blocks are used too, and %s Scrap makes up for any one ingot that's missing. Golems are fixed one at a time, and worn-out ones come in on their own.",
  "Pon los lingotes de los que está hecha cada pieza. También se usan los cofres a %s bloques, y %s de Chatarra sustituye a un lingote que falte. Los gólems se reparan de uno en uno, y los dañados vienen solos.",
  "Leg die Barren rein, aus denen die Teile sind. Kisten im Umkreis von %s Blöcken zählen mit, und %s Schrott ersetzt einen fehlenden Barren. Golems werden nacheinander repariert, beschädigte kommen von selbst.",
  "放入各零件所用的锭。%s 格内的箱子也会被使用，%s 个废料可代替一个缺少的锭。傀儡会逐个维修，受损的会自己走来。")
t(G + "msg.repair_queued", "In line for repair: %s", "En la cola: %s", "In der Warteschlange: %s", "已排队等待维修：%s")
t(G + "status.garage_full", "all four places in the Garage are taken", "los cuatro puestos del Taller están ocupados", "alle vier Plätze in der Garage sind belegt", "车库的四个位置都满了")

F = G + "fab."
t(F + "cost", "Takes %s of one material", "Usa %s de un material", "Braucht %s von einem Material", "需要 %s 个同种材料")
t(F + "material.tip", "What to make it from. The arrows go through the materials you have on you or in the slots below.",
  "De qué hacerla. Las flechas pasan por los materiales que llevas o que hay en los huecos de abajo.",
  "Woraus es gemacht wird. Die Pfeile gehen durch die Materialien, die du dabeihast oder die unten liegen.", "选择材料。箭头可切换你身上或下方格子里的材料。")
t(F + "no_material", "No material", "Sin material", "Kein Material", "没有材料")
t(F + "amount.tip", "How many to make. Hold Shift for steps of 10.", "Cuántas hacer. Mayús para ir de 10 en 10.", "Wie viele. Umschalt für Zehnerschritte.", "制作数量。按住 Shift 每次加减 10。")
t(F + "uses", "%s / %s", "%s / %s", "%s / %s", "%s / %s")
t(F + "make", "Make", "Hacer", "Bauen", "制作")
t(F + "make.tip", "Takes the material from the slots below, then from your inventory.", "Usa el material de los huecos de abajo y luego el de tu inventario.",
  "Nimmt das Material aus den Fächern unten, dann aus deinem Inventar.", "先使用下方格子里的材料，再使用你背包里的。")
t(F + "nonstop", "Nonstop", "Sin parar", "Dauerlauf", "连续")
t(F + "nonstop.tip", "Keeps making this part for as long as there's material. Good with hoppers.", "Sigue haciendo esta pieza mientras haya material. Ideal con tolvas.",
  "Baut dieses Teil, solange Material da ist. Gut mit Trichtern.", "只要有材料就一直制作这个零件。适合搭配漏斗。")
t(F + "stop", "Stop", "Parar", "Stopp", "停止")
t(F + "left", "%s left", "Quedan %s", "Noch %s", "剩余 %s")
t(F + "slots.tip", "Material. Take it back whenever you like.", "Material. Recupéralo cuando quieras.", "Material. Du kannst es jederzeit wieder rausnehmen.", "材料。随时可以取回。")
t(F + "need", "Not enough material for even one.", "No hay material ni para una.", "Nicht genug Material für auch nur eins.", "材料连一个都不够做。")

C = G + "car."
t(C + "title", "Car Lift", "Elevador de coches", "Hebebühne", "汽车升降台")
t(C + "install", "Install the lift", "Instalar el elevador", "Hebebühne einbauen", "安装升降台")
t(C + "install.help", "Add a car lift to this Garage. Build a rig on it piece by piece, or bring one in to swap its engine and wheels, bolt on gadgets and paint it. Up to three more can be parked inside.",
  "Añade un elevador a este Taller. Monta en él un vehículo pieza a pieza, o trae uno para cambiarle motor y ruedas, ponerle accesorios y pintarlo. Caben tres más aparcados.",
  "Bau eine Hebebühne in diese Garage. Setz darauf ein Fahrzeug Stück für Stück zusammen, oder fahr eins rein, um Motor und Räder zu tauschen, Extras anzubauen und es zu lackieren. Drei weitere kannst du drinnen parken.",
  "为这座车库加装汽车升降台。可以一件件组装车辆，或开进来更换引擎和车轮、加装配件、喷漆。还能再停放三辆。")
t(C + "too_small", "A car lift needs a Garage of at least 5 x 5 inside.", "Un elevador necesita un Taller de al menos 5 x 5 por dentro.", "Eine Hebebühne braucht innen mindestens 5 x 5.", "升降台需要内部至少 5 x 5 的车库。")
t(C + "installed", "The lift is in. Time to build something.", "Elevador instalado. A construir.", "Die Hebebühne steht. Zeit, was zu bauen.", "升降台装好了，开始造车吧。")
t(C + "needs", "You need %s more %s", "Te faltan %s de %s", "Dir fehlen noch %s %s", "还需要 %s 个%s")
t(C + "strip_first", "Take the other parts off first.", "Quita antes las demás piezas.", "Bau zuerst die anderen Teile ab.", "先拆下其他零件。")
t(C + "first.frame", "Start with the frame.", "Empieza por el chasis.", "Fang mit dem Rahmen an.", "先装车架。")
t(C + "first.engine", "It needs an engine first.", "Antes necesita un motor.", "Erst braucht es einen Motor.", "先装引擎。")
t(C + "first.wheels", "It needs wheels first.", "Antes necesita ruedas.", "Erst braucht es Räder.", "先装车轮。")
t(C + "first.body", "It needs a body first.", "Antes necesita carrocería.", "Erst braucht es eine Karosserie.", "先装车身。")
t(C + "done", "That's the last piece. Roll it out!", "Era la última pieza. ¡A la calle!", "Das war das letzte Teil. Raus damit!", "最后一个零件装好了，开出去吧！")
t(C + "unfinished", "It isn't finished yet.", "Aún no está terminado.", "Es ist noch nicht fertig.", "还没有完工。")
t(C + "lift_taken", "There's already a rig on the lift.", "Ya hay un vehículo en el elevador.", "Auf der Bühne steht schon ein Fahrzeug.", "升降台上已经有车了。")
t(C + "no_rig", "None of your rigs is close by, and none is parked here.", "No hay vehículos tuyos cerca ni aparcados aquí.", "Keins deiner Fahrzeuge ist in der Nähe oder hier geparkt.", "附近没有你的车，这里也没有停放。")
t(C + "parking_full", "All three parking places are taken.", "Las tres plazas están ocupadas.", "Alle drei Parkplätze sind belegt.", "三个车位都满了。")
t(C + "rack_full", "Empty the roof rack first.", "Vacía antes la baca.", "Leer zuerst den Dachträger.", "先清空车顶架。")
t(C + "out", "Roll it out", "Sacarlo", "Rausfahren", "开出去")
t(C + "out.tip", "Drives the finished rig out through the garage door.", "Saca el vehículo terminado por la puerta del taller.", "Fährt das fertige Fahrzeug durchs Garagentor raus.", "把完工的车从车库门开出去。")
t(C + "out_packed", "No room outside, so here it is packed up.", "No hay sitio fuera, así que aquí lo tienes plegado.", "Draußen ist kein Platz, also bekommst du es verpackt.", "外面没有空间，已打包给你。")
t(C + "raise", "Put rig on lift", "Subir vehículo", "Aufbocken", "把车放上去")
t(C + "raise.tip", "Takes your nearest rig, or the first one parked here.", "Coge tu vehículo más cercano o el primero aparcado aquí.", "Nimmt dein nächstes Fahrzeug oder das erste hier geparkte.", "使用离你最近的车，或停在这里的第一辆。")
t(C + "park", "Park it", "Aparcar", "Parken", "停放")
t(C + "park.tip", "Packs the finished rig away in the Garage.", "Guarda el vehículo terminado en el Taller.", "Stellt das fertige Fahrzeug in der Garage ab.", "把完工的车存放在车库里。")
t(C + "parked", "Parked", "Plazas", "Geparkt", "停放")
t(C + "parked.tip", "Three more rigs, packed up. Put them in and take them out like any item.", "Tres vehículos más, plegados. Ponlos y sácalos como cualquier objeto.",
  "Drei weitere Fahrzeuge, verpackt. Rein und raus wie jedes andere Item.", "可再存放三辆打包的车，像普通物品一样放入取出。")
t(C + "supplies.tip", "Supplies, shared with the Repairs page. Parts are also paid for from chests nearby and from your inventory.",
  "Suministros, los mismos que en Reparar. Las piezas también se pagan con cofres cercanos y tu inventario.",
  "Vorräte, gemeinsam mit der Reparaturseite. Teile werden auch aus Kisten in der Nähe und deinem Inventar bezahlt.", "与维修页共用的补给。附近箱子和你的背包也会被使用。")
t(C + "empty", "Empty", "Vacío", "Leer", "空")
t(C + "frame", "Frame", "Chasis", "Rahmen", "车架")
t(C + "body", "Body", "Carrocería", "Karosserie", "车身")
t(C + "build", "Build", "Montar", "Bauen", "制造")
t(C + "add", "Add", "Poner", "Dran", "安装")
t(C + "swap", "Swap", "Cambiar", "Tausch", "更换")
t(C + "fitted", "Done", "Hecho", "Fertig", "完成")
t(C + "strip", "Take it off and get materials back", "Quitar y recuperar materiales", "Abbauen und Material zurückbekommen", "拆下并取回材料")
t(C + "other", "Click for another kind", "Clic para otro tipo", "Klick für eine andere Art", "点击切换种类")
t(C + "cost.frame", "Frame", "Chasis", "Rahmen", "车架")
t(C + "cost.engine", "Engine", "Motor", "Motor", "引擎")
t(C + "cost.wheels", "Each one", "Cada una", "Pro Stück", "每个")
t(C + "cost.body", "Body", "Carrocería", "Karosserie", "车身")
for k, n, tip in (
        ("stock", ("Stock engine", "Motor de serie", "Serienmotor", "标准引擎"), ("Gets you there.", "Cumple.", "Bringt dich hin.", "够用。")),
        ("v8", ("V8 engine", "Motor V8", "V8-Motor", "V8 引擎"), ("15% faster, drinks half as much fuel again.", "15% más rápido, gasta la mitad más.", "15 % schneller, braucht halb so viel mehr Sprit.", "快15%，油耗多一半。")),
        ("nitro", ("Nitro engine", "Motor nitro", "Nitro-Motor", "氮气引擎"), ("25% faster and any rig can boost (hold jump). Drinks double the fuel.", "25% más rápido y cualquier vehículo puede acelerar (mantén saltar). Gasta el doble.",
         "25 % schneller, und jedes Fahrzeug kann boosten (Springen halten). Doppelter Verbrauch.", "快25%，任何车都能加速冲刺（按住跳跃）。油耗翻倍。"))):
    t(C + "engine." + k, *n)
    t(C + "engine." + k + ".tip", *tip)
for k, w, tr, sk, tip in (
        ("stock", ("Wheels", "Ruedas", "Räder", "车轮"), ("Tracks", "Orugas", "Ketten", "履带"), ("Skirt", "Faldón", "Schürze", "气垫"),
         ("Plain and dependable.", "Sencillas y fiables.", "Schlicht und zuverlässig.", "朴实可靠。")),
        ("slicks", ("Slicks", "Lisas", "Slicks", "光头胎"), ("Fast tracks", "Orugas rápidas", "Schnelle Ketten", "高速履带"), ("Light skirt", "Faldón ligero", "Leichte Schürze", "轻型气垫"),
         ("12% faster.", "12% más rápido.", "12 % schneller.", "快12%。")),
        ("offroad", ("Off-road", "Todoterreno", "Gelände", "越野胎"), ("Deep tracks", "Orugas hondas", "Grobe Ketten", "深纹履带"), ("Tall skirt", "Faldón alto", "Hohe Schürze", "高气垫"),
         ("Climbs half a block higher, a touch slower.", "Sube medio bloque más, algo más lento.", "Klettert einen halben Block höher, etwas langsamer.", "可多爬半格，略慢。")),
        ("spiked", ("Spiked", "Con pinchos", "Stachelig", "尖刺轮"), ("Spiked tracks", "Orugas con pinchos", "Stachelketten", "尖刺履带"), ("Spiked skirt", "Faldón con pinchos", "Stachelschürze", "尖刺气垫"),
         ("Hits twice as hard when you ram something.", "Embiste el doble de fuerte.", "Rammt doppelt so hart.", "撞击伤害翻倍。"))):
    t(C + "wheels." + k, *w)
    t(C + "tracks." + k, *tr)
    t(C + "skirt." + k, *sk)
    t(C + "wheels." + k + ".tip", *tip)
t(C + "gadget.on", "Click to bolt it on (uses one)", "Clic para montarlo (gasta uno)", "Klick zum Anbauen (verbraucht eins)", "点击安装（消耗一个）")
t(C + "gadget.off", "Click to take it off", "Clic para quitarlo", "Klick zum Abbauen", "点击拆下")
t(C + "paint.tip", "Paint it for 2 Scrap", "Pintarlo por 2 de Chatarra", "Lackieren für 2 Schrott", "花费 2 个废料喷漆")
t(C + "paint", "Paint", "Pintar", "Lackieren", "喷漆")
t(C + "paint.back", "Back to parts", "Volver a piezas", "Zu den Teilen", "返回零件")
t(C + "paint.shop", "Paint this rig any color you like", "Pinta este vehículo del color que quieras", "Lackiere dieses Fahrzeug in jeder Farbe", "把这辆车喷成任意颜色")
t(C + "paint.pick", "Pick any color. It's free.", "Elige un color. Es gratis.", "Such dir eine Farbe aus. Kostenlos.", "任选颜色，免费。")
t(C + "paint.free", "Free", "Gratis", "Kostenlos", "免费")
for k, n in (("plain", ("No paint", "Sin pintura", "Unlackiert", "无涂装")), ("camo", ("Camo", "Camuflaje", "Tarnmuster", "迷彩")), ("chrome", ("Chrome", "Cromo", "Chrom", "镀铬")),
             ("flames", ("Flames", "Llamas", "Flammen", "火焰")), ("hazard", ("Hazard stripes", "Franjas de peligro", "Warnstreifen", "警示条纹")),
             ("rust", ("Rust", "Óxido", "Rost", "锈迹")), ("tiger", ("Tiger", "Tigre", "Tiger", "虎纹"))):
    t(C + "paint." + k, *n)

# ------------------------------------------------------------------ the Linker
L = G + "linker."
t(L + "golems", "GOLEMS %s", "GÓLEMS %s", "GOLEMS %s", "傀儡 %s")
t(L + "none", "None of your golems is within 60 blocks.", "Ninguno de tus gólems está a menos de 60 bloques.", "Keiner deiner Golems ist im Umkreis von 60 Blöcken.", "60 格内没有你的傀儡。")
t(L + "clear_one", "Clear this link", "Borrar este enlace", "Diesen Link löschen", "清除此链接")
t(L + "clear_all", "Clear all links", "Borrar todos los enlaces", "Alle Links löschen", "清除全部链接")
t(L + "clear_all.tip", "Clears every link this golem has. Its job stays the same.", "Borra todos los enlaces de este gólem. Su trabajo no cambia.",
  "Löscht alle Links dieses Golems. Sein Job bleibt gleich.", "清除这个傀儡的全部链接，工作不变。")
t(L + "marking", "Marking: %s", "Marcando: %s", "Markiert: %s", "正在标记：%s")
t(L + "mode.tip", "%s: %s. Click to mark this kind next, then right-click a block.", "%s: %s. Clic para marcar este tipo y luego clic derecho en un bloque.",
  "%s: %s. Klicken, um das als Nächstes zu markieren, dann Rechtsklick auf einen Block.", "%s：%s。点击选择标记类型，然后右键方块。")
t(L + "group.tip", "Groups: right-click golems to add them. Click again for the next number.", "Grupos: clic derecho en gólems para añadirlos. Otro clic pasa al siguiente número.",
  "Gruppen: Rechtsklick auf Golems fügt sie hinzu. Nochmal klicken für die nächste Nummer.", "编组：右键傀儡加入。再次点击切换编号。")
t(L + "unmarked", "not marked", "sin marcar", "nicht markiert", "未标记")
t(L + "forget", "Forget", "Borrar", "Löschen", "清空")
t(L + "forget.tip", "Clears the places marked on the Linker itself. Golems keep their links.", "Borra los sitios marcados en el propio Enlazador. Los gólems conservan sus enlaces.",
  "Löscht die Markierungen auf dem Linker selbst. Golems behalten ihre Links.", "清空链接器自身的标记，傀儡的链接不受影响。")
t("tooltip.golemgarage.linker_h1", "Right-click the air: open it", "Clic derecho al aire: abrirlo", "Rechtsklick in die Luft: öffnen", "右键空气：打开界面")

# ------------------------------------------------------------------ the Scrap Run
W = G + "raceway."
t(W + "invite", "Everyone's heading out to the Scrap Run. No road, no rules, just twice round the wasteland against all three crews. You in? First back takes 16 emeralds and a cup.",
  "Todos salen hacia la Carrera de Chatarra. Sin carretera y sin reglas: dos vueltas al páramo contra los tres talleres. ¿Te apuntas? El primero en volver se lleva 16 esmeraldas y una copa.",
  "Alle fahren raus zum Schrottrennen. Keine Straße, keine Regeln, nur zweimal durchs Ödland gegen alle drei Crews. Dabei? Wer zuerst zurück ist, kriegt 16 Smaragde und einen Pokal.",
  "大家都去废铁狂奔了。没有路，没有规矩，和三支车队在荒原上跑两圈。来吗？第一个回来的拿16颗绿宝石和一座奖杯。")
t(W + "accept", "Race", "Correr", "Fahren", "参赛")
t(W + "accept.tip", "Takes you out to the wasteland, with your rig if it's close by. You come back to this spot afterwards.",
  "Te lleva al páramo, con tu vehículo si está cerca. Después vuelves a este sitio.",
  "Bringt dich raus ins Ödland, mit deinem Fahrzeug, wenn es in der Nähe ist. Danach kommst du hierher zurück.",
  "带你去荒原，附近的车也会一起去。结束后回到这里。")
t(W + "decline", "No thanks", "No, gracias", "Nein danke", "不了")
t(W + "decline.tip", "Maybe next time.", "Otra vez será.", "Vielleicht nächstes Mal.", "下次吧。")
t(W + "declined", "Suit yourself.", "Tú te lo pierdes.", "Wie du meinst.", "随你。")
t(W + "no_invite", "That challenge is over.", "Ese reto ya pasó.", "Die Einladung ist abgelaufen.", "挑战已经过期。")
t(W + "welcome", "This is the Scrap Run. %s times round. Follow the red smoke, any way you like.",
  "Esta es la Carrera de Chatarra. %s vueltas. Sigue el humo rojo por donde quieras.",
  "Das hier ist das Schrottrennen. %s Runden. Folge dem roten Rauch, egal auf welchem Weg.",
  "这里是废铁狂奔，共 %s 圈。跟着红烟走，怎么走随你。")
t(W + "welcome_loaner", "This is the Scrap Run. %s times round. Follow the red smoke, any way you like. You had no rig close by, so here's a loaner. Hold jump for nitro.",
  "Esta es la Carrera de Chatarra. %s vueltas. Sigue el humo rojo por donde quieras. No tenías vehículo cerca, así que te prestamos uno. Mantén saltar para el nitro.",
  "Das hier ist das Schrottrennen. %s Runden. Folge dem roten Rauch, egal auf welchem Weg. Du hattest kein Fahrzeug dabei, also kriegst du eins geliehen. Springen halten für Nitro.",
  "这里是废铁狂奔，共 %s 圈。跟着红烟走，怎么走随你。附近没有你的车，借你一辆。按住跳跃使用氮气。")
t(W + "result", "Place %s in %s. You've already won today's prize.", "Puesto %s en %s. Ya ganaste el premio de hoy.", "Platz %s in %s. Den Preis für heute hast du schon.", "第 %s 名，用时 %s。今天的奖励已领取。")
t(W + "result_prize", "Place %s in %s. Prize: %s emeralds.", "Puesto %s en %s. Premio: %s esmeraldas.", "Platz %s in %s. Preis: %s Smaragde.", "第 %s 名，用时 %s。奖励：%s 颗绿宝石。")
t("golemgarage.race.status_run", "Place %s/%s   Round %s/%s   Flare %s/%s   %s blocks   %s", "Puesto %s/%s   Vuelta %s/%s   Bengala %s/%s   %s bloques   %s",
  "Platz %s/%s   Runde %s/%s   Fackel %s/%s   %s Blöcke   %s", "名次 %s/%s   圈数 %s/%s   信号 %s/%s   %s格   %s")
t(W + "leaving", "Heading home in a few seconds.", "Volvemos a casa en unos segundos.", "In ein paar Sekunden geht's nach Hause.", "几秒后送你回去。")
t("screen.golemgarage.rival.raceway", "Scrap Run",
  "Carrera de Chatarra",
  "Schrottrennen",
  "废铁狂奔")
t("screen.golemgarage.rival.raceway.tip", "Takes you out to the wasteland for an unofficial race against all three crews, twice round. You come back here afterwards. No rig? They lend you one.",
  "Te lleva al páramo para una carrera clandestina contra los tres talleres: dos vueltas. Después vuelves aquí. ¿Sin vehículo? Te prestan uno.",
  "Bringt dich raus ins Ödland zu einem inoffiziellen Rennen gegen alle drei Crews, zwei Runden. Danach kommst du hierher zurück. Kein Fahrzeug? Sie leihen dir eins.",
  "带你去荒原，与三支车队来一场私下的比赛，共两圈。之后会回到这里。没有车？他们借你一辆。")
t("screen.golemgarage.race.raceway", "Scrap Run",
  "Carrera de Chatarra",
  "Schrottrennen",
  "废铁狂奔")
t("screen.golemgarage.race.raceway.tip", "Head out to the wasteland and race all three crews. Friends sitting in rigs by this board come too. The prize is once a day.",
  "Sal al páramo y compite contra los tres talleres. Los amigos sentados en vehículos junto al tablón también van. El premio es una vez al día.",
  "Fahr raus ins Ödland und tritt gegen alle drei Crews an. Freunde, die hier in Fahrzeugen sitzen, kommen mit. Den Preis gibt's einmal am Tag.",
  "前往荒原与三支车队比赛。坐在附近车里的朋友也会一起去。奖励每天一次。")
t("jei.golemgarage.info.linker", "A handheld controller. Right-click the air to open it: see what every golem nearby is linked to, and clear one link or all of them. Pick what to mark, right-click a block to mark it, then right-click a golem to link it. Hold it to see every golem's links in the world. Jobs don't need it: show a golem its places from the Job tab.",
  "Un mando de mano. Clic derecho al aire para abrirlo: mira a qué está enlazado cada gólem cercano y borra un enlace o todos. Elige qué marcar, clic derecho en un bloque para marcarlo y luego en un gólem para enlazarlo. Sostenlo para ver los enlaces en el mundo. Los trabajos no lo necesitan: enséñale los sitios desde la pestaña Trabajo.",
  "Eine Fernbedienung. Rechtsklick in die Luft öffnet sie: Sieh, womit jeder Golem in der Nähe verlinkt ist, und lösch einen Link oder alle. Wähl aus, was du markierst, Rechtsklick auf einen Block markiert ihn, Rechtsklick auf einen Golem verlinkt ihn. In der Hand zeigt sie alle Links in der Welt. Für Jobs brauchst du sie nicht: Zeig dem Golem seine Orte im Job-Tab.",
  "手持遥控器。右键空气打开：查看附近每个傀儡的链接，清除单个或全部。选择标记类型，右键方块标记，再右键傀儡建立链接。手持时可在世界中看到所有链接。普通工作不需要它：在工作页面直接指给傀儡看即可。")
t("jei.golemgarage.info.fabricator", "Builds golem parts with a robot arm. Right-click it, pick a part, a material and how many, then press Make. It takes 6 to 9 of one material per part and no other ingredients. Material can be taken back out at any time. Hoppers feed it from the sides and empty it from below (use Nonstop).",
  "Fabrica piezas de gólem con un brazo robot. Clic derecho, elige pieza, material y cantidad, y pulsa Hacer. Usa de 6 a 9 de un material por pieza y nada más. Puedes recuperar el material cuando quieras. Las tolvas lo alimentan por los lados y lo vacían por abajo (usa Sin parar).",
  "Baut Golemteile mit einem Roboterarm. Rechtsklick, Teil, Material und Anzahl wählen, dann auf Bauen. Pro Teil 6 bis 9 von einem Material, sonst nichts. Material kannst du jederzeit wieder rausnehmen. Trichter füllen es von der Seite und leeren es von unten (mit Dauerlauf).",
  "用机械臂制造傀儡零件。右键打开，选择零件、材料和数量，再点制作。每个零件需要 6 到 9 个同种材料，无需其他原料。材料随时可以取回。漏斗可从侧面送料、从底部取货（使用连续模式）。")
t(G + "garage.lift_hint", "Put broken golems and ingots in on the Repairs page.", "Pon gólems averiados y lingotes en la página Reparar.", "Kaputte Golems und Barren kommen auf die Reparaturseite.", "在维修页放入损坏的傀儡和锭。")
t(G + "msg.garage_hint", "Right-click it to put broken golems and ingots in.", "Clic derecho para meter gólems averiados y lingotes.", "Rechtsklick, um kaputte Golems und Barren reinzulegen.", "右键打开，放入损坏的傀儡和锭。")
GONE = [F + "feed", F + "status", F + "shape", J + "advanced", J + "advanced.tip", J + "use_rules", J + "rules_off"]


# ------------------------------------------------------------------ the Linker's look
def linker_icon():
    from itemkit import Scene, Paint, Draw, Faces
    sc = Scene(k=2)
    def face(f, r):
        w, h = f.w, f.h
        f.rect(w // 2 - 6, 2, w // 2 + 5, h - 5, "#0c1216")
        for i, c in enumerate(("#7cf0d8", "#77aaff", "#ffaa55")):
            f.rect(w // 2 - 4, 4 + i * 3, w // 2 + (2 - i), 4 + i * 3, c)
        f.rect(3, h // 2 - 2, 7, h // 2 + 2, "#10131a")
        f.rect(4, h // 2 - 2, 6, h // 2, "#5a6680")
        for x, y, c in ((w - 6, h // 2 - 4, "#ff6a5a"), (w - 9, h // 2 - 1, "#6aa8ff"), (w - 3, h // 2 - 1, "#ffd35a"), (w - 6, h // 2 + 2, "#6ae08a")):
            f.rect(x, y, x + 1, y + 1, c)
    body = "#3a4358"
    sc.box((-12, -1.6, -6), (24, 3.2, 11), Faces(Paint(body), top=Draw(body, face)))
    for s in (-1, 1):
        sc.box((s * 9 - 3, -1.8, 3), (6, 3.6, 8), Paint("#2a3142"))
    sc.box((6, -0.6, -11), (1.2, 1.2, 6), Paint("#8a94aa"))
    sc.box((5.5, -1.1, -13), (2.2, 2.2, 2.2), Paint("#ff5a4a"), glow=True)
    return sc.render(yaw=-24, pitch=52)


def linker_texture():
    from PIL import Image, ImageDraw
    im = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, 31, 31], fill="#3a4358")
    import random
    r = random.Random(3)
    for y in range(32):
        for x in range(32):
            if r.random() < 0.22:
                im.putpixel((x, y), (54, 63, 84, 255) if r.random() < .5 else (64, 74, 98, 255))
    # The face, 24 x 12 at 0,0.
    d.rectangle([0, 0, 23, 11], outline="#566280")
    d.rectangle([7, 1, 16, 9], fill="#0c1216", outline="#161a24")
    for i, (c, w) in enumerate((("#7cf0d8", 6), ("#77aaff", 4), ("#ffaa55", 5))):
        d.line([9, 3 + i * 2, 9 + w, 3 + i * 2], fill=c)
    d.rectangle([2, 4, 5, 7], fill="#10131a")
    for x, y, c in ((20, 3, "#ff6a5a"), (18, 5, "#6aa8ff"), (22, 5, "#ffd35a"), (20, 7, "#6ae08a")):
        im.putpixel((x, y), tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    d.rectangle([24, 0, 31, 7], fill="#262c3b")      # grips
    d.rectangle([24, 8, 27, 11], fill="#ff5a4a")     # the antenna's light
    d.rectangle([28, 8, 31, 11], fill="#8a94aa")     # metal
    d.rectangle([0, 12, 31, 15], fill="#2e3546")     # edges
    return im


def generate(assets, data, lang):
    for k in GONE:
        lang.pop(k, None)
    for k, v in T.items():
        lang[k] = v[0]
    models = os.path.join(assets, "models/item")

    def cube(a, b, uv, up=None, rot=None, glow=False):
        e = {"from": a, "to": b, "faces": {f: {"uv": [c / 2 for c in (up if up and f == "up" else uv)], "texture": "#t"} for f in ("north", "south", "east", "west", "up", "down")}}
        if rot:
            e["rotation"] = rot
        if glow:
            e["light_emission"] = 15
            e["shade"] = False
        return e
    hand = {"textures": {"t": MODID + ":item/golem_linker_3d", "particle": MODID + ":item/golem_linker_3d"}, "elements": [
        cube([1, 7, 5], [15, 9, 12], [0, 12, 31, 15], up=[0, 0, 24, 12]),
        cube([1, 6.6, 10], [4.4, 9.2, 15], [24, 0, 31, 7]),
        cube([11.6, 6.6, 10], [15, 9.2, 15], [24, 0, 31, 7]),
        cube([2.2, 9, 7.4], [4.2, 10.2, 9.4], [28, 8, 31, 11]),
        cube([11.4, 7.6, 1.5], [12.1, 8.3, 5], [28, 8, 31, 11]),
        cube([11.1, 7.3, 0.2], [12.4, 8.6, 1.5], [24, 8, 27, 11], glow=True)],
        "display": {
            "firstperson_righthand": {"rotation": [38, -4, 0], "translation": [-3.0, 3.6, -2.5], "scale": [0.8, 0.8, 0.8]},
            "firstperson_lefthand": {"rotation": [38, 4, 0], "translation": [-3.0, 3.6, -2.5], "scale": [0.8, 0.8, 0.8]},
            "thirdperson_righthand": {"rotation": [62, 0, 0], "translation": [0, 2.5, 1.5], "scale": [0.62, 0.62, 0.62]},
            "thirdperson_lefthand": {"rotation": [62, 0, 0], "translation": [0, 2.5, 1.5], "scale": [0.62, 0.62, 0.62]}}}
    _json(os.path.join(models, "golem_linker_hand.json"), hand)
    flat = {"parent": "minecraft:item/generated", "textures": {"layer0": MODID + ":item/golem_linker"}}
    _json(os.path.join(models, "golem_linker.json"), {
        "loader": "neoforge:separate_transforms", "gui_light": "front", "base": {"parent": MODID + ":item/golem_linker_hand"},
        "perspectives": {p: flat for p in ("gui", "ground", "fixed", "head")}})


def icons(assets):
    tex = os.path.join(assets, "textures/item")
    linker_icon().save(os.path.join(tex, "golem_linker.png"))
    linker_texture().save(os.path.join(tex, "golem_linker_3d.png"))


def translate(here):
    for n, code in enumerate(LANGS, 1):
        p = os.path.join(here, "lang", code + ".json")
        with open(p, encoding="utf-8") as fh:
            d = json.load(fh)
        for k in GONE:
            d.pop(k, None)
        d.update({k: v[n] for k, v in T.items()})
        with open(p, "w", encoding="utf-8") as fh:
            json.dump(d, fh, indent=2, ensure_ascii=False)
