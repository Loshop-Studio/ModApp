# 晴屿桌面 · 独立离线测试版

把官方 APK 拖到 `submit-apk.cmd`，本地校验通过后，只推送版本指纹。GitHub Actions 从 `mod/` 中的独立 Android 源码构建测试 APK，发布到 [Releases](https://github.com/Loshop-Studio/ModApp/releases)。这是独立桌面，不会上传、解包修改或重新分发官方 APK，不使用 Xposed、LSPatch 或原应用的登录服务。版本指纹用于标注参考版本，不会自动移植原版功能。

> **只用于开发测试。** 包名 `org.localcampus.desk.preview`，Android 7.0+。签名密钥故意公开，任何人都能签出可覆盖安装的同包名更新，不能靠签名辨别发布者。不要放入敏感数据或当作可信的生产桌面。请只使用可信仓库的构建并比对 `SHA256SUMS`。

## Windows 使用方法

1. 使用完整的 Git 克隆（不能用 Download ZIP），在干净的 `main` 分支操作。需要仓库推送权限、Git 身份、Python 3.11+（`python` 命令）、JDK 17 或 21、Android SDK Build Tools `35.0.0`。默认找 `ANDROID_HOME`、`ANDROID_SDK_ROOT` 或当前用户的 `AppData\Local\Android\Sdk`。
2. **将本机的单个官方 APK 拖到仓库根目录的 `submit-apk.cmd`。** 也可在 PowerShell 使用以下命令（第一条仅预览，第二条才提交）：

   ```powershell
   python tools/official.py "D:\Downloads\official.apk"
   python tools/official.py "D:\Downloads\official.apk" --push
   ```

3. 打开 [Campus preview](https://github.com/Loshop-Studio/ModApp/actions/workflows/preview.yml) 查看运行状态，再从 [Releases](https://github.com/Loshop-Studio/ModApp/releases) 下载标记为 **Pre-release** 的 APK。发布还包含 APK 的 `SHA256SUMS` 和参考版本的 `reference.json`。没有正式 Latest 版。仓库需允许 Actions 运行以及此工作流用 `GITHUB_TOKEN` 写入 Releases，不需要配置签名 Secrets 或个人令牌。
4. 相同指纹不会重复提交。首次提交后，如需重新构建相同版本，在 Actions 选择 **Run workflow → main**。若远端先有更新，请先检查 `git status` 并同步，脚本不会强制覆盖。若网络问题发生在本地提交之后，先检查 `git show --stat HEAD`，确认只有预期的指纹文件再 `git push origin main`。

本地脚本使用 `apksigner` 验签、检查固定的参考证书及 `com.zykj.manage` 包名，版本基准是 1.0.32。只有包名、版本名、版本号、文件 SHA-256、公开证书 SHA-256 会写入 `upstream/official.json`。签名不同或轮换时先人工核实，不自动接受。CI 没有原始 APK，只能检查指纹文件的结构和固定值，不能替提交人重新验证原始文件。首次仅推送项目代码不发布，首次推送指纹后才发布。

## 使用桌面

- 首行“输入学校信息”直接粘贴 JSON，例如 `{"name":"青岚中学","server":"https://api.example.invalid","lcid":"demo","webServer":"https://campus.example.invalid"}`。也可只填 `{"name":"青岚中学"}`。支持 `data`、`result`、`schoolInfo` 包装和 `schoolName`、`schoolShortName` 字段。只从该 JSON 保存校名，其他字段丢弃。设备别名只在本机展示，不是设备标识。没有学校代码查询、账号密码、后台上报或网络权限。
- 首页点左上角 **菜单 → 第二屏应用管理**。搜索名称或包名，勾选后点 **已选排序** 调整顺序，然后保存。左滑或点底部 **应用** 查看第二屏。默认列出当前用户可见并可启动的应用，保存后只显示所选项目；清空也可通过菜单恢复。不会启用被系统停用、挂起或禁止启动的应用。
- 声明 `QUERY_ALL_PACKAGES` 以本机检查可见的安装包（包括没有图标的客户端）。发现可见包名包含 `linspirer`（不区分大小写）、受管工作资料或可识别的设备管理方时不进入桌面；查询抛出异常也拒绝进入。若已是默认桌面，只显示受限说明和更换默认桌面的系统入口。系统权限、用户隔离和厂商实现会影响可见范围，这不是设备未受管的证明。

## 本地构建与检查

除了上面的工具，再安装 Android SDK Platform 35，确保 `jar`、`javac`、`java` 在 PATH 中。Windows 和 Linux 均使用 Python 标准库运行：

```powershell
python tools/test_submission.py
python tools/build.py --local-apk "D:\Downloads\official.apk"
# 已有 upstream/official.json 时可以改用：
python tools/build.py
```

输出到 `dist/`，不提交。只做静态构建、签名和产物检查，不执行 APK。测试提交逻辑使用临时本地仓库和模拟的远端，不进行网络推送。CI 版本号为 `run_number × 100 + run_attempt`，本地默认版本号为 1，测试版可按签名相同、版本不降级的规则更新。

`test-signing/PUBLIC-PREVIEW.p12` 是专为该测试包新建的公开测试夹具，别名 `preview`，公开口令 `public-preview-only`。证书 SHA-256 是 `6dac0c7f223e00bcfa90645620655bdc407ca2423486ca3f81e34f404d9ba0bf`。不用于正式版，也不包含官方或其他项目的签名材料。
