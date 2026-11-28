extends Node

signal stomp_connected
signal stomp_message(destination: String, body: String)
signal stomp_failed(reason: String)

var _socket := WebSocketPeer.new()
var _pending := PackedByteArray()
var _url := ""
var _greeted := false
var _session_ready := false
var _saw_activity := false
var _next_sub := 1
var _heartbeat_wait := 10.0

func connect_to(url: String) -> void:
	_url = url
	_pending = PackedByteArray()
	_greeted = false
	_session_ready = false
	_saw_activity = false
	_heartbeat_wait = 10.0
	_socket = WebSocketPeer.new()
	_socket.supported_protocols = PackedStringArray(["v12.stomp"])
	_socket.inbound_buffer_size = 1024 * 1024
	_socket.outbound_buffer_size = 1024 * 1024
	var err := _socket.connect_to_url(url)
	if err != OK:
		stomp_failed.emit("Не удалось открыть сокет (%s)" % err)
		return
	set_process(true)

func subscribe(destination: String) -> void:
	_next_sub += 1
	_send_frame("SUBSCRIBE", {
		"id": "sub-%d" % _next_sub,
		"destination": destination,
		"ack": "auto",
	}, "")

func send_json(destination: String, payload: Dictionary) -> void:
	_send_frame("SEND", {
		"destination": destination,
		"content-type": "application/json",
	}, JSON.stringify(payload))

func _process(delta: float) -> void:
	if _socket == null:
		return
	_socket.poll()
	var state := _socket.get_ready_state()
	if state == WebSocketPeer.STATE_CONNECTING:
		_saw_activity = true
		return
	if state == WebSocketPeer.STATE_OPEN:
		_saw_activity = true
		if not _greeted:
			_greeted = true
			_send_frame("CONNECT", {
				"accept-version": "1.2",
				"heart-beat": "10000,10000",
				"host": _host(),
			}, "")
		if _session_ready:
			_heartbeat_wait -= delta
			if _heartbeat_wait <= 0.0:
				_socket.send("\n".to_utf8_buffer(), WebSocketPeer.WRITE_MODE_TEXT)
				_heartbeat_wait = 10.0
		while _socket.get_available_packet_count() > 0:
			_pending.append_array(_socket.get_packet())
		_drain()
	elif state == WebSocketPeer.STATE_CLOSED and _saw_activity:
		set_process(false)
		var reason := _socket.get_close_reason()
		if reason == "":
			reason = "Сокет закрыт (%s)" % _socket.get_close_code()
		stomp_failed.emit(reason)

func _drain() -> void:
	# Godot 4.7 cannot store a 0 byte in a String. Split the socket bytes first.
	while true:
		var zero := _pending.find(0)
		if zero < 0:
			return
		var frame := _pending.slice(0, zero)
		_pending = _pending.slice(zero + 1)
		var text := frame.get_string_from_utf8().strip_edges()
		if text == "":
			continue
		_handle_frame(text)

func _handle_frame(frame: String) -> void:
	var split_at := frame.find("\n\n")
	var head := frame
	var body := ""
	if split_at >= 0:
		head = frame.substr(0, split_at)
		body = frame.substr(split_at + 2)
	var lines := head.split("\n")
	var command := lines[0].strip_edges()
	var headers := {}
	for i in range(1, lines.size()):
		var line := lines[i]
		var colon := line.find(":")
		if colon > 0:
			headers[line.substr(0, colon)] = line.substr(colon + 1)
	if command == "CONNECTED":
		_session_ready = true
		stomp_connected.emit()
	elif command == "MESSAGE":
		stomp_message.emit(str(headers.get("destination", "")), body)
	elif command == "ERROR":
		stomp_failed.emit(body if body != "" else "Ошибка STOMP")

func _send_frame(command: String, headers: Dictionary, body: String) -> void:
	if _socket.get_ready_state() != WebSocketPeer.STATE_OPEN:
		return
	var text := command + "\n"
	for key in headers:
		text += "%s:%s\n" % [key, headers[key]]
	text += "\n" + body
	var bytes := text.to_utf8_buffer()
	bytes.append(0)
	_socket.send(bytes, WebSocketPeer.WRITE_MODE_BINARY)

func _host() -> String:
	var host := _url
	if host.begins_with("ws://"):
		host = host.substr(5)
	elif host.begins_with("wss://"):
		host = host.substr(6)
	var slash := host.find("/")
	if slash >= 0:
		host = host.substr(0, slash)
	if host == "":
		return "localhost"
	return host
