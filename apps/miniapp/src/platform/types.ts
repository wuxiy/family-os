/**
 * 平台登录接口：页面与业务代码只依赖此抽象，不直接调用 wx.* / Taro.login。
 * 新增第二个平台身份提供者时只需增加一个实现并在 index.ts 装配（ADP-07）。
 */
export interface PlatformLogin {
  /** 返回平台登录凭证 code，交给后端 /c/auth/wechat-login 或 /c/auth/join。 */
  login(): Promise<string>;
}
