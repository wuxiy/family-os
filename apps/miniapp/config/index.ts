import { defineConfig } from '@tarojs/cli';
import devConfig from './dev';
import prodConfig from './prod';

export default defineConfig(async (merge) => {
  const baseConfig = {
    projectName: 'family-os-miniapp',
    date: '2026-8-22',
    designWidth: 390,
    deviceRatio: { 640: 2.34 / 2, 750: 1, 375: 2, 828: 1.81 / 2, 390: 750 / 390 },
    sourceRoot: 'src',
    outputRoot: 'dist',
    plugins: [],
    framework: 'react',
    compiler: {
      type: 'webpack5',
      prebundle: { enable: false },
    },
    mini: {
      postcss: {
        pxtransform: {
          enable: false,
        },
        cssModules: {
          enable: false,
        },
      },
      miniCssExtractPluginOption: {
        ignoreOrder: true,
      },
    },
    h5: {
      // CEND-UI-008：H5 默认 terser output.quote_keys=true 会把类私有字段
      // 压成非法的 #"x" 语法（weapp 配置无此项）。关闭引号化即修复产物，
      // 无需升级 Taro/SWC。
      terser: {
        config: {
          output: {
            quote_keys: false,
            keep_quoted_props: false,
          },
        },
      },
    },
    alias: {
      '@': 'src',
    },
  };

  if (process.env.NODE_ENV === 'development') {
    return merge({}, baseConfig, devConfig);
  }
  return merge({}, baseConfig, prodConfig);
});
