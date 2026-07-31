# 架构说明

```mermaid
flowchart LR
  A[Android 手机] -->|HTTPS + WSS| S[Node.js Tongpin Server]
  B[Android 平板] -->|HTTPS + WSS| S
  S --> D[(SQLite 或 JSON 数据文件)]
  S --> T[地图瓦片代理与缓存]
  T --> M[地图上游服务]
```

客户端通过 WebSocket 接收实时状态、设备心跳和位置更新；HTTP API 用于配对、首次同步和历史查询。服务端只保存 24 小时的状态事件与位置事件，设备令牌只以哈希形式保存。

## 关键边界

- 配对码短时有效，配对需要拥有者确认。
- 所有设备接口都需要 Bearer 设备令牌。
- 前台 App 名称可以按包名加入私密列表。
- 位置默认只在用户开启系统权限和应用开关后上报。
- 地图瓦片经过服务端限流和内存缓存，客户端对透明占位瓦片做回退处理。
