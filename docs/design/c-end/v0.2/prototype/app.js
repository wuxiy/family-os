const app = document.getElementById("app");

const SCREEN_META = {
  entry: { title: "进入家庭", tab: null },
  home: { title: "今日", tab: "home" },
  record: { title: "快速记录", tab: "record" },
  history: { title: "记录历史", tab: "record" },
  detail: { title: "记录详情", tab: "record" },
  review: { title: "今日回顾", tab: "home" },
  plan: { title: "家庭计划", tab: "plan" },
  reminder: { title: "提醒编辑", tab: "plan" },
  messages: { title: "消息中心", tab: "home" },
  memory: { title: "记忆候选", tab: "home" },
  profile: { title: "我的", tab: "profile" }
};

function icon(name, size = 20) {
  const paths = {
    home: "<path d='M3 10.5 12 3l9 7.5'/><path d='M5 9.5V21h14V9.5'/><path d='M9 21v-7h6v7'/>",
    edit: "<path d='M12 20h9'/><path d='M16.5 3.5a2.1 2.1 0 0 1 3 3L8 18l-4 1 1-4Z'/>",
    calendar: "<rect x='3' y='5' width='18' height='16' rx='2'/><path d='M16 3v4M8 3v4M3 10h18'/>",
    user: "<circle cx='12' cy='8' r='4'/><path d='M4 21a8 8 0 0 1 16 0'/>",
    bell: "<path d='M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9'/><path d='M10 21h4'/>",
    back: "<path d='m15 18-6-6 6-6'/>",
    chevron: "<path d='m9 18 6-6-6-6'/>",
    lock: "<rect x='4' y='10' width='16' height='11' rx='2'/><path d='M8 10V7a4 4 0 0 1 8 0v3'/>",
    shield: "<path d='M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10'/><path d='m9 12 2 2 4-4'/>",
    check: "<path d='m5 12 4 4L19 6'/>",
    circle: "<circle cx='12' cy='12' r='9'/>",
    checked: "<circle cx='12' cy='12' r='9'/><path d='m8 12 2.5 2.5L16 9'/>",
    clock: "<circle cx='12' cy='12' r='9'/><path d='M12 7v5l3 2'/>",
    message: "<path d='M21 15a4 4 0 0 1-4 4H8l-5 3V7a4 4 0 0 1 4-4h10a4 4 0 0 1 4 4Z'/>",
    document: "<path d='M6 2h9l5 5v15H6Z'/><path d='M14 2v6h6M9 13h6M9 17h6'/>",
    book: "<path d='M4 19.5A2.5 2.5 0 0 1 6.5 17H20V3H6.5A2.5 2.5 0 0 0 4 5.5Z'/><path d='M4 5.5v14'/>",
    list: "<path d='M9 6h11M9 12h11M9 18h11'/><path d='M4 6h.01M4 12h.01M4 18h.01'/>",
    plus: "<path d='M12 5v14M5 12h14'/>",
    family: "<circle cx='9' cy='8' r='3'/><circle cx='17' cy='9' r='2.5'/><path d='M3 20a6 6 0 0 1 12 0M14 20a5 5 0 0 1 8 0'/>",
    cloud: "<path d='M17.5 19H7a5 5 0 1 1 1.5-9.8A6 6 0 0 1 20 11a4 4 0 0 1-2.5 8Z'/>",
    settings: "<circle cx='12' cy='12' r='3'/><path d='M19.4 15a1.7 1.7 0 0 0 .3 1.9l.1.1-2.8 2.8-.1-.1a1.7 1.7 0 0 0-1.9-.3 1.7 1.7 0 0 0-1 1.6v.2h-4V21a1.7 1.7 0 0 0-1-1.6 1.7 1.7 0 0 0-1.9.3l-.1.1L4.2 17l.1-.1a1.7 1.7 0 0 0 .3-1.9A1.7 1.7 0 0 0 3 14H2.8v-4H3a1.7 1.7 0 0 0 1.6-1 1.7 1.7 0 0 0-.3-1.9L4.2 7 7 4.2l.1.1A1.7 1.7 0 0 0 9 4.6 1.7 1.7 0 0 0 10 3v-.2h4V3a1.7 1.7 0 0 0 1 1.6 1.7 1.7 0 0 0 1.9-.3l.1-.1L19.8 7l-.1.1a1.7 1.7 0 0 0-.3 1.9 1.7 1.7 0 0 0 1.6 1h.2v4H21a1.7 1.7 0 0 0-1.6 1Z'/>",
    trash: "<path d='M4 7h16M9 7V4h6v3M7 7l1 14h8l1-14M10 11v6M14 11v6'/>",
    eye: "<path d='M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6S2 12 2 12'/><circle cx='12' cy='12' r='2.5'/>",
    inbox: "<path d='M4 4h16l2 12h-6l-2 3h-4l-2-3H2Z'/><path d='M2 16h6'/>",
    tag: "<path d='M20 13 13 20l-9-9V4h7Z'/><circle cx='8.5' cy='8.5' r='1'/>",
    wechat: "<path d='M3 10c0-3.3 3.4-6 7.5-6S18 6.7 18 10s-3.4 6-7.5 6c-1 0-2-.2-2.9-.5L4 17l1-3.1A5.4 5.4 0 0 1 3 10Z'/><path d='M12 14c.6 2.7 3.4 4.7 6.7 4.7.7 0 1.5-.1 2.1-.3L23 20l-.6-2.2A4.3 4.3 0 0 0 24 14c0-2.5-2.3-4.6-5.4-5'/>",
    logout: "<path d='M10 17l5-5-5-5M15 12H3'/><path d='M14 3h6v18h-6'/>"
  };
  return "<svg width='" + size + "' height='" + size + "' viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round' aria-hidden='true'>" + (paths[name] || paths.circle) + "</svg>";
}

function routeTo(screen) {
  const url = new URL(window.location.href);
  url.searchParams.set("screen", screen);
  window.history.replaceState({}, "", url);
  render();
}

function tabbar(active) {
  const items = [
    ["home", "今日", "home"],
    ["record", "记录", "edit"],
    ["plan", "计划", "calendar"],
    ["profile", "我的", "user"]
  ];
  return "<nav class='tabbar' aria-label='主要导航'>" + items.map(function (item) {
    return "<button type='button' data-route='" + item[0] + "' aria-current='" + (active === item[0] ? "page" : "false") + "'>" + icon(item[2], 21) + "<span>" + item[1] + "</span></button>";
  }).join("") + "</nav>";
}

function topbar(title, leftRoute, rightContent) {
  const left = leftRoute
    ? "<button class='icon-button' type='button' data-route='" + leftRoute + "' aria-label='返回'>" + icon("back", 22) + "</button>"
    : "";
  return "<div class='safe-top'></div><header class='topbar'><div class='topbar__side'>" + left + "</div><div class='topbar__title visually-hidden'>" + title + "</div><div class='topbar__side'>" + (rightContent || "") + "</div></header>";
}

function shell(name, body, options) {
  const meta = SCREEN_META[name];
  const opts = options || {};
  const classes = "screen" + (meta.tab ? " screen--tabbed" : "") + (opts.className ? " " + opts.className : "");
  return "<main class='" + classes + "' data-screen='" + name + "'>" + (opts.topbar === false ? "" : topbar(meta.title, opts.back, opts.right)) + body + (meta.tab ? tabbar(meta.tab) : "") + "</main>";
}

function entryScreen() {
  return shell("entry", [
    "<section class='entry-screen'>",
      "<div class='entry-screen__intro'>",
        "<div class='brand'>FamilyOS</div>",
        "<div class='entry-screen__copy'>",
          "<h1 class='page-title'>进入你的家庭空间</h1>",
          "<p class='page-lead'>记录生活、查看行动和接收提醒。你的家庭数据不会公开展示。</p>",
        "</div>",
      "</div>",
      "<div class='entry-screen__body'>",
        "<button class='button button--primary button--wide' type='button' data-route='home'>" + icon("wechat", 20) + "<span>微信登录</span></button>",
        "<div class='entry-divider'>或使用家庭邀请码</div>",
        "<div class='field'>",
          "<label for='invite'>家庭邀请码</label>",
          "<input class='input' id='invite' inputmode='numeric' placeholder='例如：381 624' aria-describedby='invite-help' />",
          "<span class='field__helper' id='invite-help'>邀请码由家庭 Owner 在 Web 端生成</span>",
        "</div>",
        "<button class='button button--secondary button--wide' type='button' data-route='home'>绑定家庭</button>",
      "</div>",
      "<p class='entry-screen__foot'>登录即表示你已阅读隐私说明。敏感记录是否发送给云端 AI，始终由你决定。</p>",
    "</section>"
  ].join(""), { topbar: false });
}

function homeScreen() {
  const messageButton = "<button class='icon-button' type='button' data-route='messages' aria-label='打开消息中心'>" + icon("bell", 21) + "<span class='icon-button__badge'>3</span></button>";
  return shell("home", [
    "<div class='page-pad'>",
      "<header class='page-head'>",
        "<p class='page-head__eyeline'>8 月 21 日 · 星期五</p>",
        "<h1 class='page-title'>晚上好，爸爸</h1>",
        "<p class='page-lead'>今天先把最重要的一件事做好。</p>",
      "</header>",
      "<section class='section section--first'>",
        "<div class='surface-callout surface-callout--accent'>",
          "<div class='callout-label'>" + icon("check", 18) + "<span>今日最重要行动</span></div>",
          "<h2 class='callout-title'>睡前由爸爸陪孩子完成洗漱，并给她两个可选步骤。</h2>",
          "<p class='callout-copy'>建议话术：“你想先刷牙，还是先洗脸？”</p>",
          "<button class='button button--primary button--wide' type='button' data-route='plan'>查看并反馈</button>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>今天的记录</h2><button class='text-link' type='button' data-route='history'>查看历史 " + icon("chevron", 15) + "</button></div>",
        "<div class='progress-copy'><span>已记录 1 条</span><strong>晚间记录已完成</strong></div>",
        "<div class='progress-line' style='--progress: 72%'><span></span></div>",
        "<button class='button button--secondary button--wide' type='button' data-route='record'>" + icon("edit", 18) + "<span>再记一条</span></button>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>接下来</h2><span class='section__meta'>2 项</span></div>",
        "<div class='row-list'>",
          "<button class='list-row list-row--button' type='button' data-route='reminder'>",
            "<span class='list-row__icon'>" + icon("clock", 18) + "</span>",
            "<span class='list-row__copy'><strong>给奶奶打电话</strong><span>今晚问问她这周睡得怎么样</span></span>",
            "<span class='list-row__aside'><span>20:30</span>" + icon("chevron", 15) + "</span>",
          "</button>",
          "<button class='list-row list-row--button' type='button' data-route='memory'>",
            "<span class='list-row__icon list-row__icon--warm'>" + icon("book", 18) + "</span>",
            "<span class='list-row__copy'><strong>1 条记忆待确认</strong><span>孩子第一次自己收好玩具</span></span>",
            "<span class='list-row__aside'>" + icon("chevron", 15) + "</span>",
          "</button>",
        "</div>",
      "</section>",
    "</div>"
  ].join(""), { right: messageButton });
}

function recordScreen() {
  return shell("record", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<p class='page-head__eyeline'>2026 年 8 月 21 日</p>",
        "<h1 class='page-title'>记录今天</h1>",
        "<p class='page-lead'>先写发生了什么，其他信息可以稍后补充。</p>",
      "</header>",
      "<div class='status-banner' id='record-status' data-visible='false'>" + icon("check", 18) + "<span>已保存到家庭记录</span></div>",
      "<section class='section section--first'>",
        "<div class='field'>",
          "<label for='journal-content'>今天发生了什么？</label>",
          "<textarea class='textarea' id='journal-content' aria-describedby='journal-help'>晚饭前，孩子想继续玩，不愿意洗手。先说出她的情绪，再给两个选择后，她自己走进了洗手间。</textarea>",
          "<span class='field__helper' id='journal-help'>内容会在本机自动保存为草稿</span>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>涉及成员</h2><span class='section__meta'>可多选</span></div>",
        "<div class='chip-row'>",
          "<button class='chip' type='button' data-chip aria-pressed='true'>孩子</button>",
          "<button class='chip' type='button' data-chip aria-pressed='true'>爸爸</button>",
          "<button class='chip' type='button' data-chip aria-pressed='false'>妈妈</button>",
          "<button class='chip' type='button' data-chip aria-pressed='false'>奶奶</button>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>快速补充</h2></div>",
        "<div class='chip-row'>",
          "<button class='chip' type='button' data-chip aria-pressed='true'>" + icon("tag", 15) + "孩子成长</button>",
          "<button class='chip' type='button' data-chip aria-pressed='false'>轻松</button>",
          "<button class='chip' type='button' data-chip aria-pressed='false'>值得保存</button>",
        "</div>",
        "<div class='option-row'>",
          "<div class='option-row__copy'><strong>允许 AI 分析</strong><span>用于生成今日回顾</span></div>",
          "<button class='switch' type='button' role='switch' aria-checked='true' data-switch aria-label='允许 AI 分析'></button>",
        "</div>",
        "<div class='privacy-note'>" + icon("lock", 15) + "<span>云端 AI 许可已开启；这条记录可以单独关闭。</span></div>",
      "</section>",
      "<div class='sticky-action'>",
        "<button class='button button--primary button--wide' id='save-record' type='button' data-save-record>保存记录</button>",
      "</div>",
    "</div>"
  ].join(""));
}

function historyScreen() {
  return shell("history", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<h1 class='page-title'>记录历史</h1>",
        "<p class='page-lead'>按时间回看家庭里真实发生的事。</p>",
      "</header>",
      "<div class='segment' role='tablist' aria-label='记录筛选'>",
        "<button type='button' role='tab' aria-selected='true' data-segment>全部</button>",
        "<button type='button' role='tab' aria-selected='false' data-segment>孩子</button>",
        "<button type='button' role='tab' aria-selected='false' data-segment>家庭</button>",
      "</div>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>今天</h2><span class='section__meta'>1 条</span></div>",
        "<div class='timeline-list'>",
          "<button class='timeline-row list-row--button' type='button' data-route='detail'>",
            "<span class='timeline-row__time'>19:42</span>",
            "<span class='timeline-row__copy'><strong>先接住情绪，再给选择</strong><p>晚饭前，孩子想继续玩，不愿意洗手……</p><span class='meta-line'><span class='tag tag--accent'>孩子成长</span><span class='tag'>轻松</span></span></span>",
          "</button>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>昨天</h2><span class='section__meta'>2 条</span></div>",
        "<div class='timeline-list'>",
          "<button class='timeline-row list-row--button' type='button' data-route='detail'>",
            "<span class='timeline-row__time'>21:08</span>",
            "<span class='timeline-row__copy'><strong>孩子自己收好了玩具</strong><p>提醒一次后，她把积木放回了盒子。</p></span>",
          "</button>",
          "<button class='timeline-row list-row--button' type='button' data-route='detail'>",
            "<span class='timeline-row__time'>18:20</span>",
            "<span class='timeline-row__copy'><strong>晚饭后一起散步</strong><p>全家在楼下走了十五分钟。</p></span>",
          "</button>",
        "</div>",
      "</section>",
    "</div>"
  ].join(""), { back: "record" });
}

function detailScreen() {
  return shell("detail", [
    "<article class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<p class='page-head__eyeline'>8 月 21 日 · 19:42</p>",
        "<h1 class='page-title'>先接住情绪，再给选择</h1>",
        "<div class='meta-line'><span>爸爸记录</span><span>·</span><span>已同步</span></div>",
      "</header>",
      "<section class='section section--first'>",
        "<div class='article-copy'>",
          "<p>晚饭前，孩子想继续玩，不愿意洗手。先说出她的情绪，再给两个选择后，她自己走进了洗手间。</p>",
          "<p class='quote-line'>“你还想再玩一会儿，我知道。现在你想先刷牙，还是先洗脸？”</p>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>记录信息</h2></div>",
        "<div class='row-list'>",
          "<div class='option-row'><div class='option-row__copy'><strong>涉及成员</strong><span>孩子、爸爸</span></div><div class='member-stack'><span class='avatar avatar--small'>孩</span><span class='avatar avatar--small'>爸</span></div></div>",
          "<div class='option-row'><div class='option-row__copy'><strong>场景与情绪</strong><span>孩子成长 · 轻松</span></div><span class='tag tag--accent'>已整理</span></div>",
          "<div class='option-row'><div class='option-row__copy'><strong>隐私与 AI</strong><span>家庭可见 · 允许分析</span></div>" + icon("lock", 18) + "</div>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='button-row'>",
          "<button class='button button--secondary' type='button'>" + icon("edit", 17) + "<span>编辑记录</span></button>",
          "<button class='button button--danger' type='button'>" + icon("trash", 17) + "<span>删除</span></button>",
        "</div>",
        "<button class='button button--primary button--wide' type='button' data-route='review'>" + icon("document", 18) + "<span>查看今日回顾</span></button>",
      "</section>",
    "</article>"
  ].join(""), { back: "history" });
}

function reviewScreen() {
  return shell("review", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<p class='page-head__eyeline'>基于今天 1 条允许分析的记录</p>",
        "<h1 class='page-title'>今日回顾</h1>",
        "<div class='privacy-note'>" + icon("cloud", 15) + "<span>DeepSeek · 云端 AI 已开启</span></div>",
      "</header>",
      "<section class='section section--first'>",
        "<div class='review-block'><span class='review-block__label'>值得肯定</span><p>你没有急着讲道理，而是先说出了孩子当下的感受。</p></div>",
        "<div class='review-block'><span class='review-block__label'>需要注意</span><p>给选择时保持两个选项即可，避免让选择本身变成新的负担。</p></div>",
      "</section>",
      "<section class='section'>",
        "<div class='surface-callout surface-callout--accent'>",
          "<div class='callout-label'>" + icon("check", 18) + "<span>明天一个行动 · 草稿</span></div>",
          "<h2 class='callout-title'>睡前流程里继续使用“两项选择”。</h2>",
          "<p class='callout-copy'>建议话术：“你想自己关灯，还是请爸爸关灯？”</p>",
          "<button class='button button--primary button--wide' type='button' data-route='reminder'>确认并设置提醒</button>",
          "<button class='button button--quiet button--wide' type='button'>编辑行动</button>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<button class='list-row list-row--button' type='button' data-route='memory'>",
          "<span class='list-row__icon list-row__icon--warm'>" + icon("book", 18) + "</span>",
          "<span class='list-row__copy'><strong>1 条记忆候选</strong><span>进入长期记忆前仍需你确认</span></span>",
          "<span class='list-row__aside'>" + icon("chevron", 15) + "</span>",
        "</button>",
      "</section>",
    "</div>"
  ].join(""), { back: "home" });
}

function planScreen() {
  return shell("plan", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<p class='page-head__eyeline'>8 月 21 日</p>",
        "<h1 class='page-title'>家庭计划</h1>",
        "<p class='page-lead'>只保留今天需要执行和即将到来的事项。</p>",
      "</header>",
      "<div class='segment' role='tablist' aria-label='计划类型'>",
        "<button type='button' role='tab' aria-selected='true' data-segment>今天</button>",
        "<button type='button' role='tab' aria-selected='false' data-segment>提醒</button>",
        "<button type='button' role='tab' aria-selected='false' data-segment>已完成</button>",
      "</div>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>今天</h2><span class='section__meta'>1 / 3 完成</span></div>",
        "<div class='row-list'>",
          "<div class='list-row task-row' data-complete='false'>",
            "<button class='check-control' type='button' data-check data-checked='false' aria-label='标记完成'>" + icon("circle", 22) + "</button>",
            "<div class='list-row__copy'><strong>陪孩子完成睡前洗漱</strong><span>完成后补一句孩子的回应</span></div>",
            "<div class='list-row__aside'><span>20:45</span></div>",
          "</div>",
          "<div class='list-row task-row' data-complete='false'>",
            "<button class='check-control' type='button' data-check data-checked='false' aria-label='标记完成'>" + icon("circle", 22) + "</button>",
            "<div class='list-row__copy'><strong>给奶奶打电话</strong><span>问问她这周睡得怎么样</span></div>",
            "<div class='list-row__aside'><span>20:30</span></div>",
          "</div>",
          "<div class='list-row task-row' data-complete='true'>",
            "<button class='check-control' type='button' data-check data-checked='true' aria-label='重新打开'>" + icon("checked", 22) + "</button>",
            "<div class='list-row__copy'><strong>记录今天发生的事</strong><span>已于 19:42 完成</span></div>",
            "<div class='list-row__aside'><span>完成</span></div>",
          "</div>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>明天</h2></div>",
        "<button class='list-row list-row--button' type='button' data-route='reminder'>",
          "<span class='list-row__icon'>" + icon("clock", 18) + "</span>",
          "<span class='list-row__copy'><strong>带孩子去公园</strong><span>上午 09:30 · 站内 + 微信</span></span>",
          "<span class='list-row__aside'>" + icon("chevron", 15) + "</span>",
        "</button>",
      "</section>",
      "<div class='sticky-action'><button class='button button--primary button--wide' type='button' data-route='reminder'>" + icon("plus", 18) + "<span>新建提醒</span></button></div>",
    "</div>"
  ].join(""));
}

function reminderScreen() {
  return shell("reminder", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<h1 class='page-title'>设置提醒</h1>",
        "<p class='page-lead'>提醒本身不包含敏感记录正文。</p>",
      "</header>",
      "<section class='section section--first'>",
        "<div class='field'><label for='reminder-title'>提醒内容</label><input class='input' id='reminder-title' value='给奶奶打电话' /><span class='field__helper'>在消息中心和已授权渠道显示</span></div>",
        "<div class='form-row'>",
          "<div class='field'><label for='reminder-date'>日期</label><input class='input' id='reminder-date' value='2026-08-21' /></div>",
          "<div class='field'><label for='reminder-time'>时间</label><input class='input' id='reminder-time' value='20:30' /></div>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>提醒渠道</h2></div>",
        "<div class='option-row'>",
          "<div class='option-row__copy'><strong>站内消息</strong><span>始终保留一条可追溯记录</span></div>",
          "<button class='switch' type='button' role='switch' aria-checked='true' disabled aria-label='站内消息已开启'></button>",
        "</div>",
        "<div class='option-row'>",
          "<div class='option-row__copy'><strong>微信订阅消息</strong><span>需要你主动授权本次消息</span></div>",
          "<button class='switch' type='button' role='switch' aria-checked='true' data-switch aria-label='微信订阅消息'></button>",
        "</div>",
        "<div class='surface-callout surface-callout--accent'>",
          "<div class='callout-label'>" + icon("wechat", 18) + "<span>本次订阅已允许</span></div>",
          "<p class='callout-copy'>若微信投递失败，站内消息仍会保留，并显示失败原因。</p>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='option-row'><div class='option-row__copy'><strong>提醒对象</strong><span>爸爸（当前账号）</span></div><span class='tag tag--accent'>自己</span></div>",
        "<div class='option-row'><div class='option-row__copy'><strong>来源</strong><span>手动创建</span></div>" + icon("chevron", 17) + "</div>",
      "</section>",
      "<div class='sticky-action'><button class='button button--primary button--wide' type='button' data-route='plan'>保存提醒</button></div>",
    "</div>"
  ].join(""), { back: "plan" });
}

function messagesScreen() {
  return shell("messages", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<h1 class='page-title'>消息中心</h1>",
        "<p class='page-lead'>提醒、待确认事项和投递状态都保留在这里。</p>",
      "</header>",
      "<div class='segment' role='tablist' aria-label='消息筛选'><button type='button' role='tab' aria-selected='true' data-segment>全部</button><button type='button' role='tab' aria-selected='false' data-segment>未读 3</button></div>",
      "<section class='section'>",
        "<div class='row-list'>",
          "<button class='list-row list-row--button list-row--unread' type='button' data-message data-route='plan'>",
            "<span class='list-row__icon'>" + icon("clock", 18) + "</span>",
            "<span class='list-row__copy'><strong>20:30 给奶奶打电话</strong><span>问问她这周睡得怎么样</span><span class='notification-state notification-state--success'>" + icon("check", 13) + "微信已投递</span></span>",
            "<span class='list-row__aside'><span>刚刚</span>" + icon("chevron", 15) + "</span>",
          "</button>",
          "<button class='list-row list-row--button list-row--unread' type='button' data-message data-route='memory'>",
            "<span class='list-row__icon list-row__icon--warm'>" + icon("book", 18) + "</span>",
            "<span class='list-row__copy'><strong>有一条记忆等待确认</strong><span>确认后才会进入长期家庭记忆</span></span>",
            "<span class='list-row__aside'><span>19:48</span>" + icon("chevron", 15) + "</span>",
          "</button>",
          "<button class='list-row list-row--button list-row--unread' type='button' data-message data-route='review'>",
            "<span class='list-row__icon list-row__icon--info'>" + icon("document", 18) + "</span>",
            "<span class='list-row__copy'><strong>今日回顾已经生成</strong><span>一个明日行动草稿待确认</span></span>",
            "<span class='list-row__aside'><span>19:45</span>" + icon("chevron", 15) + "</span>",
          "</button>",
          "<div class='list-row'>",
            "<span class='list-row__icon'>" + icon("bell", 18) + "</span>",
            "<span class='list-row__copy'><strong>明天 09:30 去公园</strong><span>站内消息已安排</span><span class='notification-state notification-state--warning'>" + icon("clock", 13) + "等待投递</span></span>",
            "<span class='list-row__aside'><span>昨天</span></span>",
          "</div>",
        "</div>",
      "</section>",
      "<section class='section'><button class='text-link' type='button' data-route='profile'>调整消息偏好 " + icon("chevron", 15) + "</button></section>",
    "</div>"
  ].join(""), { back: "home" });
}

function memoryScreen() {
  return shell("memory", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<p class='page-head__eyeline'>1 / 1</p>",
        "<h1 class='page-title'>确认家庭记忆</h1>",
        "<p class='page-lead'>只有你确认后，这条内容才会进入长期记忆。</p>",
      "</header>",
      "<section class='section section--first'>",
        "<div class='surface-callout surface-callout--warm'>",
          "<div class='callout-label'>" + icon("book", 18) + "<span>来自 8 月 20 日的记录</span></div>",
          "<div class='field'><label for='memory-title'>记忆标题</label><input class='input' id='memory-title' value='孩子第一次自己收好玩具' /></div>",
          "<div class='article-copy'><p>提醒一次后，她把积木放回盒子，还回头说：“我自己来。”</p></div>",
          "<div class='meta-line'><span class='tag tag--warm'>成长瞬间</span><span class='tag'>家庭可见</span></div>",
        "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='review-block'><span class='review-block__label'>为什么值得保存</span><p>这是一条清楚、具体、可能具有长期意义的自主行为记录。</p></div>",
        "<div class='review-block'><span class='review-block__label'>敏感度</span><p>普通家庭内容；确认后可随时编辑或删除。</p></div>",
      "</section>",
      "<div class='sticky-action'>",
        "<button class='button button--secondary' type='button' data-route='home'>暂不保存</button>",
        "<button class='button button--primary' type='button' data-route='home'>确认保存</button>",
      "</div>",
    "</div>"
  ].join(""), { back: "home" });
}

function profileScreen() {
  return shell("profile", [
    "<div class='page-pad'>",
      "<header class='page-head page-head--compact'>",
        "<div class='profile-line'><span class='avatar'>爸</span><div><h1 class='page-title'>爸爸</h1><p class='page-head__eyeline'>Owner · 微信已绑定</p></div></div>",
      "</header>",
      "<section class='section section--first'>",
        "<div class='section__head'><h2 class='section__title'>我的家庭</h2><span class='section__meta'>4 位成员</span></div>",
        "<button class='list-row list-row--button' type='button'>",
          "<span class='list-row__icon'>" + icon("family", 18) + "</span>",
          "<span class='list-row__copy'><strong>我们的家</strong><span>爸爸、妈妈、孩子、奶奶</span></span>",
          "<span class='list-row__aside'>" + icon("chevron", 15) + "</span>",
        "</button>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>消息与提醒</h2></div>",
        "<div class='setting-row'><div class='setting-row__copy'><strong>微信订阅消息</strong><span>已允许 2 类消息</span></div><span class='notification-state notification-state--success'>" + icon("check", 13) + "已开启</span></div>",
        "<div class='setting-row'><div class='setting-row__copy'><strong>每日记录提醒</strong><span>每天 21:00</span></div><button class='switch' type='button' role='switch' aria-checked='true' data-switch aria-label='每日记录提醒'></button></div>",
        "<div class='setting-row'><div class='setting-row__copy'><strong>提醒投递记录</strong><span>查看成功、失败和取消状态</span></div>" + icon("chevron", 17) + "</div>",
      "</section>",
      "<section class='section'>",
        "<div class='section__head'><h2 class='section__title'>隐私与 AI</h2></div>",
        "<div class='setting-row'><div class='setting-row__copy'><strong>云端 AI</strong><span>DeepSeek · 运行时许可已开启</span></div><button class='switch' type='button' role='switch' aria-checked='true' data-switch aria-label='云端 AI'></button></div>",
        "<div class='setting-row'><div class='setting-row__copy'><strong>默认记录权限</strong><span>家庭可见 · 允许单条关闭 AI</span></div>" + icon("chevron", 17) + "</div>",
        "<div class='privacy-note'>" + icon("shield", 15) + "<span>完整数据导出和全量删除仍由 Owner 在 Web 管理端操作。</span></div>",
      "</section>",
      "<section class='section danger-zone'>",
        "<button class='button button--secondary button--wide' type='button'>" + icon("logout", 17) + "<span>退出登录</span></button>",
      "</section>",
    "</div>"
  ].join(""));
}

// v0.2 — distilled C-end surfaces: one primary task per screen.
function entryScreenV2() {
  return shell("entry", [
    "<section class='entry-screen entry-screen--quiet'>",
      "<div class='entry-screen__intro'>",
        "<div class='brand'>FamilyOS</div>",
        "<div class='entry-screen__copy'>",
          "<h1 class='page-title page-title--display'>回到家里</h1>",
          "<p class='page-lead'>记录日常，也记住重要的事。</p>",
        "</div>",
      "</div>",
      "<div class='entry-screen__body'>",
        "<button class='button button--primary button--wide' type='button' data-route='home'>" + icon("wechat", 19) + "<span>微信登录</span></button>",
        "<button class='text-link text-link--center' type='button'>使用家庭邀请码加入</button>",
      "</div>",
      "<p class='entry-screen__foot'>家庭数据保持私密；云端 AI 由你决定是否开启。</p>",
    "</section>"
  ].join(""), { topbar: false });
}

function homeScreenV2() {
  const messageButton = "<button class='icon-button' type='button' data-route='messages' aria-label='打开消息中心'>" + icon("bell", 20) + "<span class='dot-badge'></span></button>";
  return shell("home", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm page-head--with-action'>",
        "<p class='page-head__eyeline'>8 月 21 日 · 星期五</p>",
        "<h1 class='page-title page-title--display'>晚上好，爸爸</h1>",
        messageButton,
      "</header>",
      "<section class='focus-block'>",
        "<span class='focus-block__label'>今晚</span>",
        "<h2>陪孩子完成洗漱，给她两个选择。</h2>",
        "<p>“先刷牙，还是先洗脸？”</p>",
        "<button class='button button--primary' type='button' data-route='plan'>完成后反馈</button>",
      "</section>",
      "<section class='quiet-list' aria-label='今日其他事项'>",
        "<button class='quiet-row' type='button' data-route='record'><span><strong>今天已记录</strong><small>1 条家庭记录</small></span><span>继续记录 " + icon("chevron", 15) + "</span></button>",
        "<button class='quiet-row' type='button' data-route='reminder'><span><strong>给奶奶打电话</strong><small>问问她这周睡得怎么样</small></span><time>20:30</time></button>",
      "</section>",
    "</div>"
  ].join(""), { topbar: false });
}

function recordScreenV2() {
  return shell("record", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'>",
        "<p class='page-head__eyeline'>8 月 21 日</p>",
        "<h1 class='page-title page-title--display'>记录今天</h1>",
      "</header>",
      "<div class='status-banner' id='record-status' data-visible='false'>" + icon("check", 17) + "<span>已保存</span></div>",
      "<section class='writing-area'>",
        "<label class='visually-hidden' for='journal-content'>今天发生了什么</label>",
        "<textarea class='textarea textarea--writing' id='journal-content'>晚饭前，孩子想继续玩，不愿意洗手。先说出她的情绪，再给两个选择后，她自己走进了洗手间。</textarea>",
        "<span class='draft-note'>草稿已自动保存</span>",
      "</section>",
      "<button class='summary-row' type='button'>",
        "<span>孩子、爸爸 · 孩子成长</span>",
        "<span>调整 " + icon("chevron", 15) + "</span>",
      "</button>",
      "<div class='consent-line'>" + icon("lock", 14) + "<span>允许 AI 分析此记录</span><button class='text-link' type='button'>关闭</button></div>",
      "<div class='primary-dock'><button class='button button--primary button--wide' type='button' data-save-record>保存记录</button></div>",
    "</div>"
  ].join(""), { topbar: false });
}

function historyScreenV2() {
  return shell("history", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'><h1 class='page-title page-title--display'>记录</h1><p class='page-lead'>按日回看。</p></header>",
      "<section class='journal-group'>",
        "<h2>今天</h2>",
        "<button class='journal-row' type='button' data-route='detail'><time>19:42</time><span><strong>先接住情绪，再给选择</strong><small>孩子想继续玩，不愿意洗手……</small></span></button>",
      "</section>",
      "<section class='journal-group'>",
        "<h2>昨天</h2>",
        "<button class='journal-row' type='button' data-route='detail'><time>21:08</time><span><strong>孩子自己收好了玩具</strong><small>她把积木放回盒子，说“我自己来”。</small></span></button>",
        "<button class='journal-row' type='button' data-route='detail'><time>18:20</time><span><strong>晚饭后一起散步</strong><small>全家在楼下走了十五分钟。</small></span></button>",
      "</section>",
    "</div>"
  ].join(""), { back: "record" });
}

function detailScreenV2() {
  return shell("detail", [
    "<article class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'>",
        "<p class='page-head__eyeline'>8 月 21 日 · 19:42</p>",
        "<h1 class='page-title page-title--display'>先接住情绪，再给选择</h1>",
      "</header>",
      "<div class='reading-copy'><p>晚饭前，孩子想继续玩，不愿意洗手。先说出她的情绪，再给两个选择后，她自己走进了洗手间。</p><blockquote>“你还想再玩一会儿，我知道。现在你想先刷牙，还是先洗脸？”</blockquote></div>",
      "<button class='summary-row' type='button'><span>孩子、爸爸 · 家庭可见 · AI 已允许</span><span>详情 " + icon("chevron", 15) + "</span></button>",
      "<div class='single-action'><button class='button button--primary button--wide' type='button' data-route='review'>查看今日回顾</button><button class='text-link' type='button'>编辑记录</button></div>",
    "</article>"
  ].join(""), { back: "history" });
}

function reviewScreenV2() {
  return shell("review", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'><p class='page-head__eyeline'>基于今天 1 条记录</p><h1 class='page-title page-title--display'>今日回顾</h1></header>",
      "<section class='reflection'>",
        "<p>你先说出了孩子的感受，再给出选择。这个顺序值得继续。</p>",
        "<p class='reflection__note'>给选择时保持两个选项即可。</p>",
      "</section>",
      "<section class='action-draft'>",
        "<span>明天的行动 · 待确认</span>",
        "<h2>睡前继续使用“两项选择”。</h2>",
        "<p>“你想自己关灯，还是请爸爸关灯？”</p>",
        "<button class='button button--primary button--wide' type='button' data-route='reminder'>确认行动</button>",
      "</section>",
      "<button class='summary-row' type='button' data-route='memory'><span>1 条记忆候选</span><span>查看 " + icon("chevron", 15) + "</span></button>",
      "<p class='ai-footnote'>DeepSeek · 云端 AI 已开启</p>",
    "</div>"
  ].join(""), { back: "home" });
}

function planScreenV2() {
  return shell("plan", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'><p class='page-head__eyeline'>8 月 21 日</p><h1 class='page-title page-title--display'>今天</h1></header>",
      "<section class='task-list' aria-label='今天的家庭计划'>",
        "<div class='task-row-lite' data-complete='false'><button class='check-control' type='button' data-check data-checked='false' aria-label='标记完成'>" + icon("circle", 23) + "</button><span><strong>给奶奶打电话</strong><small>20:30</small></span></div>",
        "<div class='task-row-lite' data-complete='false'><button class='check-control' type='button' data-check data-checked='false' aria-label='标记完成'>" + icon("circle", 23) + "</button><span><strong>陪孩子完成睡前洗漱</strong><small>20:45</small></span></div>",
        "<div class='task-row-lite' data-complete='true'><button class='check-control' type='button' data-check data-checked='true' aria-label='重新打开'>" + icon("checked", 23) + "</button><span><strong>记录今天发生的事</strong><small>19:42 已完成</small></span></div>",
      "</section>",
      "<button class='summary-row' type='button' data-route='reminder'><span>明天 · 带孩子去公园</span><span>09:30 " + icon("chevron", 15) + "</span></button>",
      "<div class='single-action'><button class='button button--secondary button--wide' type='button' data-route='reminder'>新建提醒</button></div>",
    "</div>"
  ].join(""), { topbar: false });
}

function reminderScreenV2() {
  return shell("reminder", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'><h1 class='page-title page-title--display'>设置提醒</h1></header>",
      "<section class='reminder-editor'>",
        "<label class='visually-hidden' for='reminder-title'>提醒内容</label>",
        "<input class='input input--title' id='reminder-title' value='给奶奶打电话' />",
        "<button class='summary-row' type='button'><span>时间</span><strong>今晚 20:30</strong></button>",
        "<button class='summary-row' type='button'><span>通知</span><strong>站内 + 微信</strong></button>",
        "<button class='summary-row' type='button'><span>提醒谁</span><strong>自己</strong></button>",
      "</section>",
      "<p class='privacy-copy'>提醒不会包含家庭记录正文。微信投递失败时，站内消息仍会保留。</p>",
      "<div class='primary-dock'><button class='button button--primary button--wide' type='button' data-route='plan'>保存提醒</button></div>",
    "</div>"
  ].join(""), { back: "plan" });
}

function messagesScreenV2() {
  return shell("messages", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'><h1 class='page-title page-title--display'>消息</h1><p class='page-lead'>3 条未读</p></header>",
      "<section class='message-list'>",
        "<button class='message-row is-unread' type='button' data-message data-route='plan'><span class='message-row__dot'></span><span><strong>该给奶奶打电话了</strong><small>20:30 · 微信已投递</small></span><time>刚刚</time></button>",
        "<button class='message-row is-unread' type='button' data-message data-route='memory'><span class='message-row__dot'></span><span><strong>有一条记忆等待确认</strong><small>确认后才会长期保存</small></span><time>19:48</time></button>",
        "<button class='message-row is-unread' type='button' data-message data-route='review'><span class='message-row__dot'></span><span><strong>今日回顾已经生成</strong><small>一个行动草稿待确认</small></span><time>19:45</time></button>",
        "<div class='message-row'><span class='message-row__dot'></span><span><strong>明天去公园</strong><small>09:30 · 等待投递</small></span><time>昨天</time></div>",
      "</section>",
      "<button class='text-link' type='button' data-route='profile'>消息设置</button>",
    "</div>"
  ].join(""), { back: "home" });
}

function memoryScreenV2() {
  return shell("memory", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='page-head page-head--calm'><p class='page-head__eyeline'>来自 8 月 20 日</p><h1 class='page-title page-title--display'>孩子第一次自己收好玩具</h1></header>",
      "<div class='memory-copy'><p>提醒一次后，她把积木放回盒子，还回头说：</p><blockquote>“我自己来。”</blockquote></div>",
      "<p class='memory-meta'>成长瞬间 · 家庭可见</p>",
      "<p class='privacy-copy'>确认后进入长期记忆，你仍可随时编辑或删除。</p>",
      "<div class='decision-dock'><button class='button button--secondary' type='button' data-route='home'>暂不保存</button><button class='button button--primary' type='button' data-route='home'>确认保存</button></div>",
    "</div>"
  ].join(""), { back: "home" });
}

function profileScreenV2() {
  return shell("profile", [
    "<div class='page-pad page-pad--calm'>",
      "<header class='identity-head'><span class='avatar'>爸</span><span><h1>爸爸</h1><p>我们的家 · 4 位成员</p></span></header>",
      "<section class='settings-list'>",
        "<button class='settings-row' type='button'><span><strong>家庭</strong><small>成员与家庭档案</small></span>" + icon("chevron", 16) + "</button>",
        "<button class='settings-row' type='button'><span><strong>消息与提醒</strong><small>微信已开启 · 每晚 21:00</small></span>" + icon("chevron", 16) + "</button>",
        "<button class='settings-row' type='button'><span><strong>隐私与 AI</strong><small>DeepSeek 已开启 · 单条可关闭</small></span>" + icon("chevron", 16) + "</button>",
        "<button class='settings-row' type='button'><span><strong>数据与账户</strong><small>导出、删除与登录状态</small></span>" + icon("chevron", 16) + "</button>",
      "</section>",
      "<p class='privacy-copy'>完整数据导出和全量删除由 Owner 在 Web 管理端操作。</p>",
    "</div>"
  ].join(""), { topbar: false });
}

const renderers = {
  entry: entryScreenV2,
  home: homeScreenV2,
  record: recordScreenV2,
  history: historyScreenV2,
  detail: detailScreenV2,
  review: reviewScreenV2,
  plan: planScreenV2,
  reminder: reminderScreenV2,
  messages: messagesScreenV2,
  memory: memoryScreenV2,
  profile: profileScreenV2
};

function currentScreen() {
  const value = new URL(window.location.href).searchParams.get("screen") || "entry";
  return renderers[value] ? value : "entry";
}

function render() {
  const screen = currentScreen();
  document.title = SCREEN_META[screen].title + " · FamilyOS";
  app.className = "app-root";
  app.innerHTML = renderers[screen]();
  window.scrollTo({ top: 0, behavior: "instant" });
}

app.addEventListener("click", function (event) {
  const routeTarget = event.target.closest("[data-route]");
  if (routeTarget) {
    routeTo(routeTarget.dataset.route);
    return;
  }

  const chip = event.target.closest("[data-chip]");
  if (chip) {
    chip.setAttribute("aria-pressed", chip.getAttribute("aria-pressed") === "true" ? "false" : "true");
    return;
  }

  const switchControl = event.target.closest("[data-switch]");
  if (switchControl) {
    switchControl.setAttribute("aria-checked", switchControl.getAttribute("aria-checked") === "true" ? "false" : "true");
    return;
  }

  const segment = event.target.closest("[data-segment]");
  if (segment) {
    const parent = segment.closest("[role='tablist']");
    parent.querySelectorAll("[data-segment]").forEach(function (item) {
      item.setAttribute("aria-selected", item === segment ? "true" : "false");
    });
    return;
  }

  const check = event.target.closest("[data-check]");
  if (check) {
    const next = check.dataset.checked !== "true";
    check.dataset.checked = String(next);
    check.innerHTML = icon(next ? "checked" : "circle", 22);
    check.closest(".task-row, .task-row-lite").dataset.complete = String(next);
    return;
  }

  const message = event.target.closest("[data-message]");
  if (message) {
    message.classList.remove("list-row--unread", "is-unread");
    return;
  }

  const save = event.target.closest("[data-save-record]");
  if (save) {
    save.dataset.state = "success";
    save.textContent = "已保存";
    const banner = document.getElementById("record-status");
    if (banner) banner.dataset.visible = "true";
  }
});

window.addEventListener("popstate", render);
render();
