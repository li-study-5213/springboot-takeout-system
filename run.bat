@echo off
chcp 65001 >nul
title 注册登录教学示例

echo ============================================================
echo   注册与登录功能教学示例
echo ============================================================
echo.
echo 启动前请确认：
echo   1. MySQL 已启动
echo   2. 已执行 sql\auth.sql 建库
echo   3. application.yml 里的数据库账号密码正确
echo.
echo 接口地址：http://localhost:8090
echo 测试请求：用 IDEA 打开 api.http
echo.
echo ============================================================
echo.

REM 使用自带的 Maven 包装器，不需要提前安装 Maven
call mvnw.cmd spring-boot:run

pause
