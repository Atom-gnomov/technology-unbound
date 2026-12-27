package unboundtech.common.blocks;

/**
 * Таум-Генератор из старых миров. Forge не умеет переложить номер блока на
 * другой уже существующий, поэтому номер остаётся за этой заглушкой, а её
 * тайл при первом же тике ставит на своё место Эфирный Двигатель
 * ({@code TileAethericEngine.replaceOldGenerator}). Предмета у неё нет.
 */
public class BlockOldGenerator extends BlockAethericEngine {
}
