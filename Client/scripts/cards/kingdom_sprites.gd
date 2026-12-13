class_name KingdomSprites
extends RefCounted

## Night-court art under Client/assets/sprites. Paths only — load via tex().

const RANK_PATHS := {
	"6": "res://assets/sprites/ranks/rank_vanguard.jpg",
	"7": "res://assets/sprites/ranks/rank_raider.jpg",
	"8": "res://assets/sprites/ranks/rank_footman.jpg",
	"9": "res://assets/sprites/ranks/rank_legion.jpg",
	"10": "res://assets/sprites/ranks/rank_peasant.jpg",
	"jack": "res://assets/sprites/ranks/rank_knight.jpg",
	"queen": "res://assets/sprites/ranks/rank_queen.jpg",
	"king": "res://assets/sprites/ranks/rank_marshal.jpg",
	"ace": "res://assets/sprites/ranks/rank_champion.jpg",
}

const UNIT_PATHS := {
	"yellow": "res://assets/sprites/units/unit_yellow_pixel.png",
	"green": "res://assets/sprites/units/unit_green_pixel.png",
	"blue": "res://assets/sprites/units/unit_blue_pixel.png",
	"red": "res://assets/sprites/units/unit_red_pixel.png",
}

const CARD_BACK := "res://assets/sprites/ui/card_back.jpg"
const HOURGLASS := "res://assets/sprites/ui/ui_hourglass.jpg"
const DECK := "res://assets/sprites/ui/ui_deck.jpg"
const FIELD_COURT := "res://assets/sprites/field/field_court_topdown.jpg"
const FIELD_LANES := "res://assets/sprites/field/field_lanes_pixel.jpg"
const GATE := "res://assets/sprites/field/gate_portal_pixel.png"
const WALL_HOME := "res://assets/sprites/field/wall_home_pixel.png"
const WALL_ENEMY := "res://assets/sprites/field/wall_enemy_pixel.png"
const TOWER_HOME := "res://assets/sprites/field/wall_tower_home.jpg"
const TOWER_ENEMY := "res://assets/sprites/field/wall_tower_enemy.jpg"

static var _cache: Dictionary = {}

static func clear_cache() -> void:
	_cache.clear()

static func tex(path: String) -> Texture2D:
	if path.is_empty():
		return null
	if _cache.has(path):
		return _cache[path] as Texture2D
	if not ResourceLoader.exists(path):
		return null
	var loaded := load(path)
	if loaded is Texture2D:
		_cache[path] = loaded
		return loaded
	return null

static func rank_tex(rank: String) -> Texture2D:
	return tex(str(RANK_PATHS.get(rank, "")))

static func unit_tex(color_id: String) -> Texture2D:
	return tex(str(UNIT_PATHS.get(color_id, "")))
