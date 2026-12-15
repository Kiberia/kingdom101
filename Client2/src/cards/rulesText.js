import {
  cardTags,
  tagName,
  getRankLabel,
  getColorLabel,
  unitsForRank,
} from './catalog.js';

/** Short Russian tooltip lines per tag id. */
export const TAG_RULE_TIPS = {
  vanguard:
    'Нужно покрыть. Каждая 6 в цепочке даёт +0.5 силы юнитам покрывающей карты.',
  agitator: 'Соперник берёт 2 карты из общей колоды.',
  saboteur: 'Соперник пропускает ход.',
  peaceful:
    '0 урона бунта в руке при перемирии. Юниты с половиной базовой силы.',
  blink: 'Один раз за жизнь: при враге рядом прыжок вперёд по пути.',
  infiltrator: 'Соперник берёт 5 карт из общей колоды.',
  rally: '+0.5 силы союзным юнитам того же цвета уже на поле.',
  retinue: '3 бойца из всех ворот, затем командир (+1 силы) из центра.',
  trendsetter: 'Кладётся на любую карту и заказывает цвет следующей.',
  saint:
    'Последней картой: без заказа и спавна, хил 20 + 5×цепочка, без бунта сопернику.',
  juggernaut: '1 юнит: 2 хита (3 у щита), сила 3.',
  swift: 'Скорость юнитов ×1.5.',
  medic: 'У стены врага разворот без урона; дома лечит владельца на силу.',
  shielded: '2 хита, урон стены 0.5. Щит против щита снимает по 2 хита.',
  evasive: 'Идёт по синусоиде амплитудой 0.25.',
};

const COLOR_TRAIT_TAGS = {
  yellow: ['shielded'],
  green: ['medic'],
  blue: ['evasive'],
  red: ['swift'],
};

export function getTagRuleTip(tagId) {
  return TAG_RULE_TIPS[tagId] ?? '';
}

export function formatTagRules(tagIds) {
  const out = [];
  for (const id of tagIds) {
    const tip = getTagRuleTip(id);
    if (!tip) continue;
    out.push({ id, name: tagName(id), tip });
  }
  return out;
}

export function rulesForCard(color, rank) {
  return formatTagRules(cardTags(color, rank));
}

export function rulesForColorTrait(color) {
  return formatTagRules(COLOR_TRAIT_TAGS[color] ?? []);
}

export function rulesTextForCard(color, rank) {
  const rules = rulesForCard(color, rank);
  if (rules.length === 0) {
    return 'Обычная волна без особых тегов ранга.';
  }
  return rules.map((r) => `${r.name}: ${r.tip}`).join('\n\n');
}

/**
 * One-line hover summary for a hand card.
 * @param {{ color: string, rank: string, units?: number }} card
 */
export function tipForCard(card) {
  if (!card?.color || !card?.rank) return '';
  const units = card.units ?? unitsForRank(card.rank);
  const lines = [
    `${getColorLabel(card.color)} ${getRankLabel(card.rank)} · ${units} юн.`,
  ];
  for (const r of rulesForCard(card.color, card.rank)) {
    lines.push(`${r.name}: ${r.tip}`);
  }
  // Newlines — tip-box uses white-space: pre-wrap (Godot TagTip is multi-line).
  return lines.join('\n');
}