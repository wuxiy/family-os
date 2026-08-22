export default defineAppConfig({
  pages: [
    'pages/entry/index',
    'pages/today/index',
    'pages/record-edit/index',
    'pages/record-history/index',
    'pages/record-detail/index',
    'pages/daily-review/index',
    'pages/plan/index',
    'pages/memory/index',
    'pages/profile/index',
    'pages/settings/index',
  ],
  tabBar: {
    color: '#525f54',
    selectedColor: '#16513a',
    backgroundColor: '#fbfefc',
    borderStyle: 'white',
    list: [
      { pagePath: 'pages/today/index', text: '今日' },
      { pagePath: 'pages/record-edit/index', text: '记录' },
      { pagePath: 'pages/plan/index', text: '计划' },
      { pagePath: 'pages/profile/index', text: '我的' },
    ],
  },
  window: {
    navigationStyle: 'custom',
    navigationBarTextStyle: 'black',
    navigationBarTitleText: 'FamilyOS',
    backgroundColor: '#f4f8f4',
  },
});
