/**
 * Card metadata mirrored from shared/cards.json (embedded for the browser bundle).
 */

export const COLORS = ['yellow', 'green', 'blue', 'red'];

/** @type {Record<string, string>} */
export const COLOR_LABELS = {
  yellow: 'Жёлтый',
  green: 'Зелёный',
  blue: 'Синий',
  red: 'Красный',
};

/** @type {Record<string, string>} */
export const RANK_LABELS = {
  '6': 'Застрельщик',
  '7': 'Налётчик',
  '8': 'Пехотинец',
  '9': 'Легион',
  '10': 'Крестьянин',
  jack: 'Ассасин',
  queen: 'Королева',
  king: 'Маршал',
  ace: 'Чемпион',
};

export const CARD_CATALOG = {
  colors: COLORS,
  handSize: 4,
  losingDamage: 101,
  turnSeconds: 20,
  paceOpenMs: 5000,
  paceMidMs: 5000,
  tags: {
    vanguard: {
      name: 'Застрельщик',
      mustCover: true,
      fixedHits: 1,
      fixedPower: 1,
      coverDamageBonus: 0.5,
    },
    agitator: { name: 'Агитатор', opponentDraws: 2 },
    saboteur: { name: 'Диверсант', skipsOpponent: true },
    peaceful: { name: 'Мирный', rebellionDamage: false, powerMult: 0.5 },
    blink: { name: 'Скачок', triggerRadius: 0.25, jumpDistance: 0.5, uses: 1 },
    infiltrator: { name: 'Инфильтратор', opponentDraws: 5 },
    rally: { name: 'Знаменосец', allySameColorPowerBonus: 0.5 },
    retinue: {
      name: 'Свита',
      escortCount: 3,
      commanderExtraPower: 1,
      commanderGateIndex: 1,
      targetSpread: 0.25,
    },
    trendsetter: { name: 'Трендосетер', ordersColor: true },
    saint: { name: 'Святой', finishHealBase: 20, finishHealPerSix: 5 },
    juggernaut: { name: 'Джаггернаут', hits: 2, yellowHits: 3, power: 3 },
    swift: { name: 'Стремительный', speedMult: 1.5 },
    medic: { name: 'Медик', returnsHomeToHeal: true, baseHeal: 1 },
    shielded: { name: 'Щитоносец', baseHits: 2, exitDamage: 0.5, vsSameTagHits: 2 },
    evasive: { name: 'Изворотливый', sineAmplitude: 0.25 },
  },
  colorTags: {
    red: ['swift'],
    green: ['medic'],
    yellow: ['shielded'],
    blue: ['evasive'],
  },
  ranks: [
    { id: '6', units: 1, tags: ['vanguard'] },
    { id: '7', units: 1, tags: ['agitator', 'saboteur'] },
    { id: '8', units: 8, tags: [] },
    { id: '9', units: 9, tags: [] },
    { id: '10', name: 'peasant', units: 10, tags: ['peaceful'] },
    { id: 'jack', units: 2, tags: ['blink'] },
    { id: 'queen', units: 1, tags: ['trendsetter', 'saint'] },
    { id: 'king', units: 4, tags: ['rally', 'retinue'] },
    { id: 'ace', units: 1, tags: ['saboteur', 'juggernaut'] },
  ],
  cardTags: [{ color: 'red', rank: 'king', tags: ['infiltrator'] }],
};

const RANK_BY_ID = Object.fromEntries(CARD_CATALOG.ranks.map((r) => [r.id, r]));

/**
 * @param {string} color
 * @param {string} rank
 * @returns {string[]}
 */
export function cardTags(color, rank) {
  const tags = [];
  for (const t of CARD_CATALOG.colorTags[color] ?? []) {
    tags.push(t);
  }
  const rankRow = RANK_BY_ID[rank];
  if (rankRow?.tags) {
    tags.push(...rankRow.tags);
  }
  const extra = CARD_CATALOG.cardTags.find((c) => c.color === color && c.rank === rank);
  if (extra?.tags) {
    tags.push(...extra.tags);
  }
  return tags;
}

/**
 * @param {string} tagId
 * @returns {string}
 */
export function tagName(tagId) {
  return CARD_CATALOG.tags[tagId]?.name ?? tagId;
}

/**
 * @param {string} rank
 * @returns {number}
 */
export function unitsForRank(rank) {
  return RANK_BY_ID[rank]?.units ?? 1;
}

/**
 * @param {string} rank
 * @returns {boolean}
 */
export function isQueen(rank) {
  return rank === 'queen';
}

/**
 * @param {string} rank
 * @returns {boolean}
 */
export function ordersColor(rank) {
  return rank === 'queen';
}

/**
 * @param {string} rank
 * @returns {boolean}
 */
export function rankMustCover(rank) {
  return RANK_BY_ID[rank]?.tags?.includes('vanguard') ?? false;
}

/**
 * Saint queen (last card in hand) does not require orderColor on the server.
 * @param {number} handSizeBeforePlay cards in hand including the queen
 */
export function queenNeedsOrderColor(handSizeBeforePlay) {
  return handSizeBeforePlay > 1;
}

/**
 * Mirrors MatchFlow.fits — client-side highlight only; server is authoritative.
 * @param {{ color: string, rank: string }} card
 * @param {{ color: string, rank: string } | null | undefined} discard
 * @param {string | null | undefined} orderedColor
 */
export function isLegalPlay(card, discardOrSnapshot, orderedColor) {
  if (!card?.color || !card?.rank) {
    return false;
  }
  if (
    discardOrSnapshot &&
    typeof discardOrSnapshot === 'object' &&
    Array.isArray(discardOrSnapshot.hand)
  ) {
    return isLegalPlayInSnapshot(discardOrSnapshot, card.color, card.rank);
  }
  if (isQueen(card.rank)) {
    return true;
  }
  const discard = discardOrSnapshot;
  if (!discard || typeof discard !== 'object' || !discard.color) {
    return true;
  }
  let needColor = discard.color;
  if (orderedColor != null && orderedColor !== '') {
    needColor = orderedColor;
  }
  return card.color === needColor || card.rank === discard.rank;
}

/**
 * @param {{ color: string, rank: string }} card
 * @param {{ color: string, rank: string } | null} discard
 * @param {string | null} orderedColor
 */
export function matchesDiscard(card, discard, orderedColor) {
  return isLegalPlay(card, discard, orderedColor);
}

/**
 * @param {string} color
 * @param {string} rank
 */
export function cardKey(color, rank) {
  return `${color}:${rank}`;
}

/**
 * @param {object} snapshot server snapshot
 * @param {string} color
 * @param {string} rank
 */
export function isLegalPlayInSnapshot(snapshot, color, rank) {
  // Mirror MatchFlow.fits / Client match.gd _is_legal_play — highlight only.
  // mustCover does not change fits: covering a six is color-or-rank on the discard.
  if (!snapshot) {
    return false;
  }
  if (isQueen(rank)) {
    return true;
  }
  const discard = snapshot.discard ?? null;
  const orderedColor = snapshot.orderedColor ?? null;
  return isLegalPlay({ color, rank }, discard, orderedColor);
}

/**
 * @param {object} snapshot
 * @param {string} color
 * @param {string} rank
 */
export function isPlayableInSnapshot(snapshot, color, rank) {
  if (!snapshot?.canPlay || snapshot.roundClosed) {
    return false;
  }
  if (!snapshot.yourTurn) {
    return false;
  }
  return isLegalPlayInSnapshot(snapshot, color, rank);
}

export function getRankLabel(rank) {
  return RANK_LABELS[rank] ?? rank;
}

export function getColorLabel(color) {
  return COLOR_LABELS[color] ?? color;
}

/** Aliases used by UI layers */
export const RANK_RU = RANK_LABELS;
export const COLOR_RU = COLOR_LABELS;
export const rankUnits = unitsForRank;

/**
 * @param {string} rank
 * @param {string} color
 */
export function rankTags(rank, color) {
  return cardTags(color, rank);
}