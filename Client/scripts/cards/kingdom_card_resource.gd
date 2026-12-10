@tool
class_name KingdomCardResource
extends CardResource

## Client-only display map (Variant 3). Wire ranks in shared/cards.json stay unchanged.
const RANK_LABELS := {
	"6": "Застрельщик",
	"7": "Налётчик",
	"8": "Пехотинец",
	"9": "Легион",
	"10": "Крестьянин",
	"jack": "Рыцарь",
	"queen": "Королева",
	"king": "Маршал",
	"ace": "Чемпион",
}

const RANK_SHORT := {
	"jack": "В",
	"queen": "Д",
	"king": "К",
	"ace": "Т",
}

## Color ability labels (used as the single face mark / tip titles).
const COLOR_LABELS := {
	"yellow": "Щитоносец",
	"green": "Медик",
	"blue": "Изворотливый",
	"red": "Стремительный",
}

## Enamel plate palette.
const CARD_COLORS := {
	"yellow": Color(0.949, 0.780, 0.149), # #F2C726
	"green": Color(0.2, 0.620, 0.278), # #339E47
	"blue": Color(0.227, 0.420, 0.859), # #3A6BDB
	"red": Color(0.780, 0.200, 0.180), # #C7332E
}

const FACE_TEXT := Color(0.949, 0.949, 0.969) # #F2F2F7
const FACE_BORDER := Color(0.08, 0.07, 0.06, 0.92)

const COLOR_TAGS := {
	"yellow": ["shielded"],
	"green": ["medic"],
	"blue": ["evasive"],
	"red": ["swift"],
}

const RANK_TAGS := {
	"6": ["vanguard"],
	"7": ["agitator", "saboteur"],
	"8": [],
	"9": [],
	"10": ["peaceful"],
	"jack": ["blink"],
	"queen": ["trendsetter", "saint"],
	"king": ["rally", "retinue"],
	"ace": ["saboteur", "juggernaut"],
}

const CARD_EXTRA_TAGS := {
	"red:king": ["infiltrator"],
}

const RANK_UNITS := {
	"6": 1,
	"7": 1,
	"8": 8,
	"9": 9,
	"10": 10,
	"jack": 2,
	"queen": 1,
	"king": 4,
	"ace": 1,
}

const TAG_META := {
	"vanguard": {
		"name": "Застрельщик",
		"blurb": "Нужно покрыть. Каждая 6 в цепочке даёт +0.5 силы юнитам покрывающей карты.",
	},
	"agitator": {
		"name": "Агитатор",
		"blurb": "Соперник берёт 2 карты из общей колоды.",
	},
	"saboteur": {
		"name": "Диверсант",
		"blurb": "Соперник пропускает ход.",
	},
	"peaceful": {
		"name": "Мирный",
		"blurb": "0 урона бунта в руке при перемирии. Юниты с половиной базовой силы.",
	},
	"blink": {
		"name": "Скачок",
		"blurb": "Один раз за жизнь: при враге рядом прыжок вперёд по пути.",
	},
	"infiltrator": {
		"name": "Инфильтратор",
		"blurb": "Соперник берёт 5 карт из общей колоды.",
	},
	"rally": {
		"name": "Знаменосец",
		"blurb": "+0.5 силы союзным юнитам того же цвета уже на поле.",
	},
	"retinue": {
		"name": "Свита",
		"blurb": "3 бойца из всех ворот, затем командир (+1 силы) из центра.",
	},
	"trendsetter": {
		"name": "Трендосетер",
		"blurb": "Кладётся на любую карту и заказывает цвет следующей.",
	},
	"saint": {
		"name": "Святой",
		"blurb": "Последней картой: без заказа и спавна, хил 20 + 5×цепочка, без бунта сопернику.",
	},
	"juggernaut": {
		"name": "Джаггернаут",
		"blurb": "1 юнит: 2 хита (3 у щита), сила 3.",
	},
	"swift": {
		"name": "Стремительный",
		"blurb": "Скорость юнитов ×1.5.",
	},
	"medic": {
		"name": "Медик",
		"blurb": "У стены врага разворот без урона; дома лечит владельца на силу.",
	},
	"shielded": {
		"name": "Щитоносец",
		"blurb": "2 хита, урон стены 0.5. Щит против щита снимает по 2 хита.",
	},
	"evasive": {
		"name": "Изворотливый",
		"blurb": "Идёт по синусоиде амплитудой 0.25.",
	},
}

@export var color: String = "red"
@export var rank: String = "6"
@export var title: String = "Застрельщик"
@export var color_name: String = "Стремительный"
@export var rank_short: String = "6"
@export var units: int = 1
@export var tag_ids: PackedStringArray = []
@export var tag_line: String = ""
@export var key_mark: String = ""

static func from_color_rank(color_id: String, rank_id: String) -> KingdomCardResource:
	var data := KingdomCardResource.new()
	data.color = color_id
	data.rank = rank_id
	data.title = str(RANK_LABELS.get(rank_id, rank_id))
	data.color_name = str(COLOR_LABELS.get(color_id, color_id))
	data.rank_short = str(RANK_SHORT.get(rank_id, rank_id))
	data.units = int(RANK_UNITS.get(rank_id, 1))
	data.tag_ids = PackedStringArray(card_tags(color_id, rank_id))
	data.key_mark = key_mark_for(color_id, rank_id)
	data.tag_line = data.key_mark
	data.front_layout_name = &"kingdom_layout"
	data.back_layout_name = &"kingdom_back"
	return data

static func card_tags(color_id: String, rank_id: String) -> Array:
	var tags: Array = []
	for tag in COLOR_TAGS.get(color_id, []):
		tags.append(tag)
	for tag in RANK_TAGS.get(rank_id, []):
		tags.append(tag)
	for tag in CARD_EXTRA_TAGS.get("%s:%s" % [color_id, rank_id], []):
		tags.append(tag)
	return tags

## At most one short face mark: distinctive rank/extra tag, else color ability.
static func key_mark_for(color_id: String, rank_id: String) -> String:
	var title := str(RANK_LABELS.get(rank_id, ""))
	for tag in RANK_TAGS.get(rank_id, []):
		var name := _tag_name(str(tag))
		if name != "" and name != title:
			return name
	for tag in CARD_EXTRA_TAGS.get("%s:%s" % [color_id, rank_id], []):
		var name := _tag_name(str(tag))
		if name != "":
			return name
	for tag in COLOR_TAGS.get(color_id, []):
		var name := _tag_name(str(tag))
		if name != "":
			return name
	return ""

static func _tag_name(tag: String) -> String:
	var meta: Dictionary = TAG_META.get(tag, {})
	return str(meta.get("name", ""))

static func tag_names_line(color_id: String, rank_id: String) -> String:
	var names: PackedStringArray = []
	for tag in card_tags(color_id, rank_id):
		var name := _tag_name(str(tag))
		if name != "":
			names.append(name)
	return " · ".join(names)

static func format_tag_blurbs(tags: Array) -> String:
	if tags.is_empty():
		return "Обычная волна без особых тегов ранга."
	var parts: PackedStringArray = []
	for tag in tags:
		var meta: Dictionary = TAG_META.get(str(tag), {})
		if meta.is_empty():
			continue
		parts.append("[b]%s[/b]\n%s" % [str(meta["name"]), str(meta["blurb"])])
	return "\n\n".join(parts)

static func ink_for(color_id: String) -> Color:
	# Card faces use FACE_TEXT; yellow HUD chrome (order picks) stays dark for contrast.
	if color_id == "yellow":
		return Color(0.12, 0.1, 0.08)
	return FACE_TEXT

static func panel_style(color_id: String, outlined: bool = false) -> StyleBoxFlat:
	var accent: Color = CARD_COLORS.get(color_id, Color.GRAY)
	var box := StyleBoxFlat.new()
	# Dark plate under the portrait; color is a thin frame, not a neon fill.
	box.bg_color = Color(0.07, 0.08, 0.1, 0.98)
	box.set_corner_radius_all(8)
	box.content_margin_left = 5
	box.content_margin_right = 5
	box.content_margin_top = 5
	box.content_margin_bottom = 5
	box.border_color = accent.lightened(0.08) if outlined else accent.darkened(0.22)
	box.border_width_left = 5
	box.border_width_top = 2
	box.border_width_right = 2
	box.border_width_bottom = 2
	box.shadow_size = 0
	return box
