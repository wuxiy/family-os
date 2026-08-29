import Taro from '@tarojs/taro';

/**
 * 适老字号缩放（CEND-UI-013）：读取用户微信内设置的「字体大小」
 * （fontSizeSetting，px），换算为根节点 CSS 变量 --font-scale，
 * 由全局样式把核心阅读类字号乘以该系数。应用启动后缓存一次。
 * 无系统值或异常时回退 1；上限 1.25，避免版式失衡。
 */
const BASE_FONT_SIZE = 16;
const MAX_SCALE = 1.25;

let cachedScale: number | null = null;

export function fontScale(): number {
  if (cachedScale !== null) {
    return cachedScale;
  }
  let scale = 1;
  try {
    const setting = Taro.getSystemInfoSync().fontSizeSetting;
    if (typeof setting === 'number' && setting > 0) {
      scale = Math.min(setting / BASE_FONT_SIZE, MAX_SCALE);
    }
  } catch {
    scale = 1;
  }
  cachedScale = scale;
  return cachedScale;
}
