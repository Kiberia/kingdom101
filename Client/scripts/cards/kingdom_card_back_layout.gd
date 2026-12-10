@tool
class_name KingdomCardBackLayout
extends CardLayout

@onready var _art: TextureRect = $PanelContainer/Art

func _layout_ready() -> void:
	if card_size == Vector2i.ZERO:
		card_size = Vector2i(120, 168)
	super._layout_ready()

func _update_display() -> void:
	if not is_node_ready():
		call_deferred("_update_display")
		return
	if _art != null:
		_art.texture = KingdomSprites.tex(KingdomSprites.CARD_BACK)
	display_updated.emit()
