const REPO = 'phuczs/POSE-MoneyManager';
const RELEASES_FALLBACK_URL = `https://github.com/${REPO}/releases`;
const LATEST_RELEASE_API = `https://api.github.com/repos/${REPO}/releases/latest`;

const TRANSLATIONS = {
  vi: {
    navFeatures: 'Tính năng',
    navInstall: 'Hướng dẫn cài',
    badge: 'Android 7.0+ (API 24) · Miễn phí · Firebase Sync',
    heroTitle: 'Quản lý thu chi thông minh, gọn nhẹ ngay trên Android.',
    heroSubtitle:
      'Theo dõi chi tiêu từng ngày bằng tờ lịch trực quan, nhập giao dịch siêu tốc với AI Quick Add và tự động ghi nhận biến động số dư ngân hàng.',
    downloadBtn: 'Tải APK (Android)',
    guideBtn: 'Xem cách cài đặt',
    releaseChecking: 'Đang kiểm tra phiên bản mới nhất trên GitHub Releases...',
    releaseFallback: 'Chưa có bản Release gắn thẻ — nhấn nút tải để xem trang GitHub Releases.',
    releaseReady: (tag, sizeMb, date) => `Phiên bản mới nhất: ${tag} · Dung lượng ${sizeMb} MB · Phát hành ${date}`,
    releaseNoApk: (tag) => `Phiên bản ${tag} đã có trên GitHub Releases (nhấn nút tải để mở).`,
    specOsLabel: 'Hệ điều hành',
    specSyncLabel: 'Đồng bộ',
    mockGreeting: 'Xin chào, Minh Phúc',
    mockBalanceLabel: 'Tổng số dư',
    mockCalTitle: 'Lịch chi tiêu tháng',
    mockManual: 'Nhập thủ công',
    mockQuickAdd: 'Quick Add AI',
    featuresTitle: 'Tính năng nổi bật',
    featuresSub: 'Thiết kế cho tốc độ ghi chép hàng ngày và khả năng phân tích tài chính cá nhân.',
    f1Title: 'Lịch chi tiêu từng ngày',
    f1Desc: 'Xem ngay tổng tiền đã chi trên từng ngày trong tháng ngay tại màn hình chính để kiểm soát nhịp độ tiêu dùng.',
    f2Title: 'Đọc thông báo ngân hàng',
    f2Desc: 'Tự động nhận diện thông báo biến động số dư từ app ngân hàng ngay trên thiết bị, đối soát nhanh không bỏ sót.',
    f3Title: 'Quick Add & AI Chat',
    f3Desc: 'Gõ tự nhiên như "Ăn sáng 45k" để AI tự bóc tách số tiền, danh mục; hỏi đáp tài chính và phân tích Financial DNA.',
    f4Title: 'Ngân sách & Dự báo dòng tiền',
    f4Desc: 'Đặt hạn mức theo danh mục, theo dõi thu/chi theo kỳ, dự báo số dư cuối tháng và xuất báo cáo CSV/PDF.',
    f5Title: 'Khóa sinh trắc học & Cloud Sync',
    f5Desc: 'Bảo vệ dữ liệu bằng vân tay/khuôn mặt và đồng bộ an toàn qua tài khoản Firebase của riêng bạn.',
    f6Title: 'Giao dịch định kỳ & Thử thách',
    f6Desc: 'Tự động nhắc và ghi nhận hóa đơn định kỳ, đồng thời duy trì thói quen tiết kiệm qua Savings Challenge.',
    installTitle: 'Hướng dẫn cài đặt APK trên Android',
    installSub: 'Vì ứng dụng được phát hành trực tiếp qua file APK ngoài Google Play, hãy làm theo 3 bước sau:',
    s1Title: 'Tải file APK về máy',
    s1Desc: 'Nhấn nút "Tải APK (Android)" ở đầu trang để tải bản build mới nhất từ GitHub Releases.',
    s2Title: 'Cho phép nguồn không xác định',
    s2Desc: 'Mở file vừa tải. Nếu Android hỏi, chọn Cài đặt → Bật "Cho phép từ nguồn này" cho trình duyệt của bạn.',
    s3Title: 'Cấp quyền thông báo (tùy chọn)',
    s3Desc: 'Nếu muốn tự động ghi nhận giao dịch từ ngân hàng, vào phần Bank Sync trong app để cấp quyền Notification Access.'
  },
  en: {
    navFeatures: 'Features',
    navInstall: 'Install Guide',
    badge: 'Android 7.0+ (API 24) · Free · Firebase Sync',
    heroTitle: 'Smart, fast personal finance tracking right on Android.',
    heroSubtitle:
      'Track daily spending with an interactive calendar, log expenses in seconds via AI Quick Add, and capture bank notification alerts automatically.',
    downloadBtn: 'Download APK (Android)',
    guideBtn: 'How to install',
    releaseChecking: 'Checking latest version on GitHub Releases...',
    releaseFallback: 'No tagged release yet — click download to open GitHub Releases.',
    releaseReady: (tag, sizeMb, date) => `Latest version: ${tag} · Size ${sizeMb} MB · Released ${date}`,
    releaseNoApk: (tag) => `Release ${tag} is live on GitHub Releases (click download to view).`,
    specOsLabel: 'OS Support',
    specSyncLabel: 'Cloud Sync',
    mockGreeting: 'Welcome back, Phuc',
    mockBalanceLabel: 'Total Balance',
    mockCalTitle: 'Daily Spending Calendar',
    mockManual: 'Manual Entry',
    mockQuickAdd: 'AI Quick Add',
    featuresTitle: 'Key Features',
    featuresSub: 'Built for effortless daily expense logging and clear personal cashflow insights.',
    f1Title: 'Daily Spending Calendar',
    f1Desc: 'Spot daily spending totals across the entire month directly on your Dashboard.',
    f2Title: 'Bank Notification Sync',
    f2Desc: 'Capture real-time bank balance notifications on-device to log transfers without missing a beat.',
    f3Title: 'AI Quick Add & Financial Chat',
    f3Desc: 'Type naturally like "Breakfast $5" to extract amount and category, or explore your Financial DNA.',
    f4Title: 'Budgets & Cashflow Forecast',
    f4Desc: 'Set category budgets, analyze income vs. expense trends, project month-end balance, and export CSV/PDF.',
    f5Title: 'Biometric Lock & Firebase Sync',
    f5Desc: 'Protect your wallet with biometric authentication and keep records synced across devices.',
    f6Title: 'Recurring Bills & Challenges',
    f6Desc: 'Automate repeating transactions and build saving habits with built-in Savings Challenges.',
    installTitle: 'How to Install the Android APK',
    installSub: 'Because the app is distributed directly via APK outside Google Play, follow these 3 quick steps:',
    s1Title: 'Download the APK file',
    s1Desc: 'Tap "Download APK (Android)" above to grab the latest release build from GitHub Releases.',
    s2Title: 'Allow unknown sources',
    s2Desc: 'Open the downloaded APK and enable "Allow from this source" for your browser when prompted by Android.',
    s3Title: 'Enable Notification Access (optional)',
    s3Desc: 'To capture bank alerts automatically, enable Notification Access inside the Bank Sync settings screen.'
  }
};

let currentLang = 'vi';
let latestReleaseState = { type: 'checking' };

function renderReleaseMeta() {
  const metaEl = document.getElementById('releaseMeta');
  const t = TRANSLATIONS[currentLang];

  if (latestReleaseState.type === 'apk') {
    metaEl.textContent = t.releaseReady(
      latestReleaseState.tag,
      latestReleaseState.sizeMb,
      latestReleaseState.date
    );
  } else if (latestReleaseState.type === 'no-apk') {
    metaEl.textContent = t.releaseNoApk(latestReleaseState.tag);
  } else if (latestReleaseState.type === 'fallback') {
    metaEl.textContent = t.releaseFallback;
  } else {
    metaEl.textContent = t.releaseChecking;
  }
}

function applyLanguage(lang) {
  currentLang = lang;
  const t = TRANSLATIONS[lang];
  document.documentElement.lang = lang;

  document.querySelectorAll('[data-i18n]').forEach((el) => {
    const key = el.getAttribute('data-i18n');
    if (typeof t[key] === 'string') {
      el.textContent = t[key];
    }
  });

  document.getElementById('langToggle').textContent = lang === 'vi' ? 'EN' : 'VI';
  renderReleaseMeta();
}

async function fetchLatestApk() {
  const downloadBtn = document.getElementById('downloadBtn');
  try {
    const res = await fetch(LATEST_RELEASE_API, {
      headers: { Accept: 'application/vnd.github+json' }
    });
    if (!res.ok) {
      latestReleaseState = { type: 'fallback' };
      renderReleaseMeta();
      return;
    }

    const release = await res.json();
    const apkAsset = (release.assets || []).find((a) =>
      a.name.toLowerCase().endsWith('.apk')
    );

    if (apkAsset) {
      downloadBtn.href = apkAsset.browser_download_url;
      const sizeMb = (apkAsset.size / (1024 * 1024)).toFixed(1);
      const date = new Date(release.published_at).toLocaleDateString('vi-VN');
      latestReleaseState = {
        type: 'apk',
        tag: release.tag_name || 'v1.0',
        sizeMb,
        date
      };
    } else {
      downloadBtn.href = release.html_url || RELEASES_FALLBACK_URL;
      latestReleaseState = {
        type: 'no-apk',
        tag: release.tag_name || 'latest'
      };
    }
  } catch {
    downloadBtn.href = RELEASES_FALLBACK_URL;
    latestReleaseState = { type: 'fallback' };
  }
  renderReleaseMeta();
}

document.getElementById('langToggle').addEventListener('click', () => {
  applyLanguage(currentLang === 'vi' ? 'en' : 'vi');
});

applyLanguage('vi');
fetchLatestApk();
