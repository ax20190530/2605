import {defineConfig} from "vite"
import vue from "@vitejs/plugin-vue"

/* 后端服务地址：Spring Boot 默认监听本机 8080；如后端端口调整，同步修改这里 */
const backendTarget = "http://127.0.0.1:8080"
const wsTarget = backendTarget.replace(/^http/i, "ws")

/* 开发服务器 / 预览服务器统一把 /api、/ws 代理到 Spring Boot 后端 */
const proxy = {
  "/api": {target: backendTarget, changeOrigin: true},
  "/ws": {target: wsTarget, ws: true, changeOrigin: true}
}

export default defineConfig({
  base:"./",
  plugins:[vue()],
  server:{host:"0.0.0.0", proxy},
  preview:{host:"0.0.0.0", proxy},
})