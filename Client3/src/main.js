import { BattleView } from './view/field.js';
import { loadUnitArt } from './view/textures.js';
import { MatchSession } from './net/session.js';

const RANKS = {
    '6': 'Застрельщик',
    '7': 'Налётчик',
    '8': 'Пехотинец',
    '9': 'Легион',
    '10': 'Крестьянин',
    jack: 'Рыцарь',
    queen: 'Королева',
    king: 'Маршал',
    ace: 'Чемпион',
};

const NOTICES = {
    played: 'Розыгрыш',
    queen: 'Заказ цвета',
    six: 'Кройте шестёрку',
    seven: 'Налётчик',
    red_king: 'Инфильтратор',
    ace: 'Туз',
    drew: 'Карта взята',
    passed: 'Пас',
    timeout: 'Время вышло',
    truce: 'Перемирие',
    round: 'Новый раунд',
};

const ERRORS = {
    not_your_turn: 'Сейчас ход соперника',
    unknown_card: 'Неизвестная карта',
    missing_card: 'Такой карты нет в руке',
    illegal_card: 'Нужна карта того же цвета или достоинства',
    empty_deck: 'Колода пуста',
    already_drew: 'За ход можно взять только одну карту',
    choose_color: 'Трендосетер: выберите цвет следующей карты',
    must_play: 'Есть чем покрыть шестёрку — ходите этой картой',
    round_closed: 'В этом раунде ходить уже нельзя',
    match_over: 'Матч уже закончен',
    spawning: 'Подождите — юниты ещё выходят из ворот',
    marching: 'Войска ещё на марше',
};

const COLORS = ['yellow', 'green', 'blue', 'red'];
const TICKS = 16;

const $ = (id) => document.getElementById(id);

const view = new BattleView($('view'));
view.start();
loadUnitArt().then(() => view.showPreview());

const ticksYou = $('ticks-you');
const ticksThem = $('ticks-them');
for (let i = 0; i < TICKS; i++) {
    ticksYou.appendChild(document.createElement('i'));
    ticksThem.appendChild(document.createElement('i'));
}

let latest = null;
let busy = false;
let pendingQueen = null;

const session = new MatchSession({
    onAssign(msg) {
        view.setField(msg);
        chip('Матч', session.vsBot ? 'Против бота' : 'Соперник найден');
        $('join').hidden = true;
        $('battle').hidden = false;
    },
    onState(msg) {
        if (msg.error && !msg.phase) {
            chip('Отказ', ERRORS[msg.error] || String(msg.error));
            return;
        }
        latest = msg;
        view.setField(msg);
        const units = Array.isArray(msg.units) ? msg.units : [];
        const removed = Array.isArray(msg.removed) ? msg.removed : [];
        view.showUnits(units, removed, { step: msg.step, stepMs: msg.stepMs });
        render(msg);
    },
    onFailed(reason) {
        busy = false;
        unlockJoin();
        chip('Связь', reason);
    },
});

view.onFrame = () => paintClock();

$('vs-bot').addEventListener('click', () => start(true));
$('vs-queue').addEventListener('click', () => start(false));
$('draw').addEventListener('click', () => {
    hideOrder();
    session.draw();
});

for (const color of COLORS) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'seal';
    btn.dataset.color = color;
    btn.innerHTML = `<span class="seal-disc"></span><span class="seal-rank">${colorLabel(color)}</span>`;
    btn.addEventListener('click', () => {
        if (!pendingQueen) return;
        const card = pendingQueen;
        hideOrder();
        session.play(card, color);
    });
    $('order-row').appendChild(btn);
}

function start(vsBot) {
    if (busy) return;
    busy = true;
    latest = null;
    hideOrder();
    $('result').hidden = true;
    $('vs-bot').disabled = true;
    $('vs-queue').disabled = true;
    chip('Подключение…', vsBot ? 'Матч с ботом' : 'Ждём соперника');
    session.connect({
        url: $('url').value.trim() || 'ws://127.0.0.1:8080/ws',
        name: $('name').value.trim() || 'Игрок',
        vsBot,
    });
}

function unlockJoin() {
    $('vs-bot').disabled = false;
    $('vs-queue').disabled = false;
    $('join').hidden = false;
}

function render(msg) {
    const you = Number(msg.you) === 2 ? 2 : 1;
    const yours = you === 2 ? Number(msg.damage2) || 0 : Number(msg.damage1) || 0;
    const theirs = you === 2 ? Number(msg.damage1) || 0 : Number(msg.damage2) || 0;
    const cap = Number(msg.losingDamage) || 101;
    paintTicks(ticksYou, yours / cap);
    paintTicks(ticksThem, theirs / cap);

    const phase = String(msg.phase || '');
    const notice = NOTICES[msg.notice] || '';
    let title = notice || (msg.yourTurn ? 'Ваш ход' : 'Ход соперника');
    if (msg.mustCover) title = `Кройте ×${msg.sixChain || 1}`;
    if (phase === 'GAMEOVER') {
        title = resultWord(msg.matchResult);
        $('result').hidden = false;
        $('result').textContent = title;
    } else {
        $('result').hidden = true;
    }
    const detail = [
        `Стена ${trim(yours)} / ${cap}`,
        `Чужая ${trim(theirs)}`,
        msg.orderedColor ? `Приказ: ${colorLabel(msg.orderedColor)}` : '',
    ].filter(Boolean).join(' · ');
    chip(title, detail);

    const discard = msg.discard;
    const slot = $('discard');
    if (discard && discard.color) {
        slot.className = 'seal ghost';
        slot.dataset.color = discard.color;
        if (msg.orderedColor) slot.classList.add('ordered');
        slot.querySelector('.seal-rank').textContent = RANKS[discard.rank] || discard.rank;
    } else {
        slot.className = 'seal ghost';
        delete slot.dataset.color;
        slot.querySelector('.seal-rank').textContent = 'Стол';
    }
    $('counts').textContent = `Колода ${msg.deck ?? '—'} · Рука соперника ${msg.opponentHand ?? '—'}`;

    const hand = Array.isArray(msg.hand) ? msg.hand : [];
    const canPlay = Boolean(msg.canPlay) && phase === 'BATTLE';
    const root = $('hand');
    root.replaceChildren();
    if (!hand.length) {
        const empty = document.createElement('div');
        empty.id = 'counts';
        empty.textContent = 'Рука пуста';
        root.appendChild(empty);
    }
    hand.forEach((card) => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'seal';
        btn.dataset.color = card.color;
        btn.disabled = !canPlay;
        btn.innerHTML = `<span class="seal-disc"></span><span class="seal-rank">${RANKS[card.rank] || card.rank}</span><span class="seal-n">${card.units ?? ''}</span>`;
        btn.addEventListener('click', () => choose(card, hand));
        root.appendChild(btn);
    });

    const canDraw = phase === 'BATTLE'
        && msg.yourTurn
        && !msg.spawning
        && !msg.roundClosed
        && (msg.mustCover || !msg.drew);
    $('draw').disabled = !canDraw;
}

function choose(card, hand) {
    if (card.rank === 'queen' && hand.length > 1) {
        pendingQueen = card;
        $('order').querySelector('p').textContent =
            `Королева ${colorLabel(card.color)}. Отряд её цвета. Приказ — следующая карта.`;
        $('order').hidden = false;
        return;
    }
    hideOrder();
    session.play(card);
}

function hideOrder() {
    pendingQueen = null;
    $('order').hidden = true;
}

function paintTicks(root, ratio) {
    const n = Math.max(0, Math.min(TICKS, Math.round(ratio * TICKS)));
    [...root.children].forEach((tick, i) => {
        tick.classList.toggle('on', i < n);
    });
}

function paintClock() {
    const badge = $('badge');
    if (!latest || !latest.turnDeadlineMs) {
        badge.textContent = latest && latest.phase === 'GAMEOVER' ? '•' : '—';
        return;
    }
    const left = Math.max(0, Math.ceil((Number(latest.turnDeadlineMs) - Date.now()) / 1000));
    badge.textContent = String(left);
}

function chip(title, detail) {
    $('chip-title').textContent = title;
    $('chip-detail').textContent = detail || '';
}

function resultWord(code) {
    if (code === 'WIN') return 'Победа';
    if (code === 'LOSS') return 'Поражение';
    if (code === 'DRAW') return 'Ничья';
    return 'Конец';
}

function colorLabel(color) {
    if (color === 'yellow') return 'Жёлтый';
    if (color === 'green') return 'Зелёный';
    if (color === 'blue') return 'Синий';
    if (color === 'red') return 'Красный';
    return color || '';
}

function trim(n) {
    const r = Math.round(Number(n) * 10) / 10;
    return Number.isInteger(r) ? String(r) : r.toFixed(1);
}
