# 信号解调器 V2.2
在项目目录执行 npm ci 安装开发依赖，npm run dev 启动开发服务。npm run build 执行类型检查和生产构建。使用 python3 -m http.server 8080 --directory dist 启动交付版本，浏览器访问 http://localhost:8080。
八个页面共用浏览器内的演示数据，刷新恢复初始状态。src/pages 保存页面，src/session.js 保留原型业务逻辑，SpectrumPanel.vue 管理模拟帧与频段，SpectrumViewer.vue 负责绘制。
