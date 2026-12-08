# 编译前置

所有前置 API 和核心编译类路径集中在 lib/，不会打入插件 Jar。

使用 build.ps1 -ServerRoot <已经启动过的匹配 Shiroha 26.3 目录> 自动收集核心、API、Leavesclip Mixin 与运行库。核心依赖和 MiniMessage 由 Shiroha 自身启动引导下载提供，本插件不再加载第二份；没有新增需要插件私自远程下载的运行依赖。

这些文件只用于本地编译，源码归档不附带第三方 Jar。

