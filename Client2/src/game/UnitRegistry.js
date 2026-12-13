/**
 * Snapshot units have no `rank`. Bind visual ranks when new IDs appear
 * from the current discard (the card that spawned them).
 */
export class UnitRegistry {
  constructor() {
    /** @type {Map<string, {rank:string, escort?:boolean, color:string}>} */
    this.map = new Map();
    /** @type {Map<string, number>} player -> retinue spawn count for current king wave */
    this._retinue = new Map();
    this._retinueDiscard = null;
  }

  reset() {
    this.map.clear();
    this._retinue.clear();
    this._retinueDiscard = null;
  }

  /**
   * @param {object[]} units
   * @param {object|null} discard
   * @param {string|null} notice
   */
  sync(units, discard, notice) {
    const live = new Set((units || []).map((u) => u.id));
    for (const id of [...this.map.keys()]) {
      if (!live.has(id)) this.map.delete(id);
    }

    const dKey = discard ? `${discard.color}:${discard.rank}` : null;
    if (dKey !== this._retinueDiscard) {
      this._retinue.clear();
      this._retinueDiscard = dKey;
    }

    for (const u of units || []) {
      if (this.map.has(u.id)) continue;

      let rank = discard?.rank || inferRank(u);
      let escort = false;
      const color = u.color || discard?.color || 'red';

      if (u.blinkReady) rank = 'jack';
      else if (u.hits >= 3) rank = 'ace';
      else if (!discard?.rank && u.power >= 2.8) rank = 'ace';

      if (rank === 'king') {
        const n = (this._retinue.get(u.player) || 0) + 1;
        this._retinue.set(u.player, n);
        escort = n <= 3;
      }

      void notice;
      this.map.set(u.id, { rank, escort, color });
    }
  }

  resolve(unit) {
    return this.map.get(unit.id) || {
      rank: inferRank(unit),
      escort: false,
      color: unit.color || 'red',
    };
  }
}

function inferRank(u) {
  if (u.blinkReady) return 'jack';
  if (u.hits >= 3) return 'ace';
  if (u.power >= 2.8) return 'ace';
  if (u.power >= 1.8 && u.hits >= 2) return 'king';
  return '8';
}
