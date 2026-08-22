/// <reference types="@tarojs/taro" />

declare const process: {
  env: Record<string, string | undefined>;
};

declare const defineAppConfig: <T extends object>(config: T) => T;
declare const definePageConfig: <T extends object>(config: T) => T;
