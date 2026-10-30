"""空库初始化验收：独立 MySQL、虚构密码，不连接本机业务库。"""
from datetime import datetime
from pathlib import Path
import importlib.util
import json
import os
import socket
import subprocess
import urllib.error
import urllib.request

spec = importlib.util.spec_from_file_location('account_verification', Path(__file__).with_name('verify-account-management.py'))
h = importlib.util.module_from_spec(spec)
spec.loader.exec_module(h)
h.RUN = h.ROOT / 'backend/target/initial-account-verification' / datetime.now().strftime('%Y%m%d-%H%M%S')
h.DATA = h.RUN / 'mysql-data'
h.DB_PORT, h.API_PORT = 13336, 18101
h.BASE = f'http://127.0.0.1:{h.API_PORT}/api'
passwords = {'DEFAULT_ADMIN_PASSWORD': 'ExampleAdmin-123',
             'DEFAULT_STUDENT_PASSWORD': '界' * 24,
             'DEFAULT_COUNSELOR_PASSWORD': 'ExampleTeacher-123'}

def app_env(configured, password_overrides=None):
    env = os.environ.copy()
    for key in passwords:
        env.pop(key, None)
    if configured:
        env.update(passwords)
        env.update(password_overrides or {})
    return env

def start_app(configured, suffix, jwt_secret='isolated-initial-account-test-jwt-key-2026',
              encryption_key='isolated-initial-account-encryption-key-2026', password_overrides=None):
    log = (h.RUN / f'backend-{suffix}.log').open('w', encoding='utf-8')
    process = subprocess.Popen([str(h.JAVA_HOME / 'bin/java.exe'), '-Dfile.encoding=UTF-8',
        '-jar', str(h.ROOT / 'backend/target/backend-1.0.0.jar'), '--server.address=127.0.0.1',
        f'--server.port={h.API_PORT}',
        f'--spring.datasource.url=jdbc:mysql://127.0.0.1:{h.DB_PORT}/student_mental?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true',
        '--spring.datasource.username=root', f'--spring.datasource.password={h.db_password}',
        f'--jwt.secret={jwt_secret}', f'--sms.encryption.key={encryption_key}',
        '--sms.cookie.secure=false', '--llm.provider=mock', '--llm.doubao.endpoint=http://127.0.0.1:1/unused'],
        cwd=h.RUN, env=app_env(configured, password_overrides), stdout=log, stderr=subprocess.STDOUT, creationflags=h.CHILD_FLAGS)
    return process, log

def stop(process, log):
    if process and process.poll() is None:
        process.terminate()
        process.wait(timeout=20)
    if log:
        log.close()

def accounts():
    return h.db('USE student_mental; SELECT username,password FROM sys_user ORDER BY username;').stdout

def main():
    h.RUN.mkdir(parents=True, exist_ok=False)
    for port in (h.DB_PORT, h.API_PORT):
        with socket.socket() as probe:
            probe.bind(('127.0.0.1', port))
    server = app = log = lock_process = None
    verified_server = False
    try:
        init = subprocess.run([str(h.MYSQL_HOME / 'bin/mysqld.exe'), '--no-defaults', f'--basedir={h.MYSQL_HOME}',
            f'--datadir={h.DATA}', '--initialize-insecure', f'--log-error={h.RUN / "mysql-init.log"}'],
            capture_output=True, timeout=90, creationflags=h.CHILD_FLAGS)
        if init.returncode: raise RuntimeError('隔离 MySQL 初始化失败')
        server = subprocess.Popen([str(h.MYSQL_HOME / 'bin/mysqld.exe'), '--no-defaults', f'--basedir={h.MYSQL_HOME}',
            f'--datadir={h.DATA}', f'--port={h.DB_PORT}', '--bind-address=127.0.0.1', '--mysqlx=0',
            f'--log-error={h.RUN / "mysql.log"}'], creationflags=h.CHILD_FLAGS)
        h.wait_for(lambda: h.mysql('SELECT 1', False).returncode == 0, server, '隔离 MySQL')
        if Path(h.mysql('SELECT @@datadir;').stdout.strip()).resolve() != h.DATA.resolve():
            raise RuntimeError('隔离数据库目录不匹配')
        verified_server = True
        h.db((h.ROOT / 'backend/src/main/resources/db/schema.sql').read_text(encoding='utf-8'))
        h.db("ALTER USER 'root'@'localhost' IDENTIFIED BY 'InitialVerificationOnly-2026';")
        h.db_password = 'InitialVerificationOnly-2026'

        app, log = start_app(False, 'missing')
        exit_code = app.wait(timeout=60)
        stop(app, log); app = log = None
        h.check(exit_code != 0 and h.db('USE student_mental; SELECT COUNT(*) FROM sys_user;').stdout.strip() == '0',
                'empty database with missing initial passwords stops without creating accounts')

        app, log = start_app(True, 'long-password', password_overrides={'DEFAULT_COUNSELOR_PASSWORD': '界' * 25})
        exit_code = app.wait(timeout=60)
        stop(app, log); app = log = None
        h.check(exit_code != 0 and h.db('USE student_mental; SELECT COUNT(*) FROM sys_user;').stdout.strip() == '0',
                'overlong UTF-8 initial password stops without inserting any accounts')

        for suffix, overrides in [('short-jwt', {'jwt_secret': 'short-test-jwt'}),
                                  ('short-encryption', {'encryption_key': 'short-test-key'})]:
            app, log = start_app(True, suffix, **overrides)
            exit_code = app.wait(timeout=60)
            stop(app, log); app = log = None
            h.check(exit_code != 0 and h.db('USE student_mental; SELECT COUNT(*) FROM sys_user;').stdout.strip() == '0',
                    f'{suffix} stops startup before inserting accounts')

        lock_sql = ("USE student_mental; LOCK TABLES sys_user WRITE; "
                    "SELECT GET_LOCK('readiness_init_guard',0); DO SLEEP(45); UNLOCK TABLES;")
        lock_process = subprocess.Popen([str(h.MYSQL_HOME / 'bin/mysql.exe'), '--no-defaults',
            '--host=127.0.0.1', f'--port={h.DB_PORT}', '--user=root', f'--password={h.db_password}',
            '--batch', '-e', lock_sql], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
            creationflags=h.CHILD_FLAGS)
        h.wait_for(lambda: h.db("SELECT IS_USED_LOCK('readiness_init_guard') IS NOT NULL;").stdout.strip() == '1',
                   lock_process, '初始化阻塞测试')
        app, log = start_app(True, 'configured')
        h.wait_for(lambda: h.api('GET', '/auth/me')['code'] == 503, app, '启动期间就绪保护')
        request = urllib.request.Request(h.BASE + '/auth/me', headers={'Origin': 'http://127.0.0.1:15185'})
        try:
            urllib.request.urlopen(request, timeout=5)
            raise AssertionError('启动期间请求不应成功')
        except urllib.error.HTTPError as error:
            h.check(error.code == 503 and error.headers.get('Access-Control-Allow-Origin') == 'http://127.0.0.1:15185',
                    'requests during blocked initialization return 503 with allowed CORS origin')
        lock_process.terminate(); lock_process.wait(timeout=10); lock_process = None
        h.wait_for(lambda: h.api('GET', '/auth/me')['code'] == 401, app, '测试后端')
        h.wait_for(lambda: h.db('USE student_mental; SELECT COUNT(*) FROM sys_user;').stdout.strip() == '3',
                   app, '演示账号初始化')
        for user, key in [('admin', 'DEFAULT_ADMIN_PASSWORD'), ('student', 'DEFAULT_STUDENT_PASSWORD'),
                          ('counselor', 'DEFAULT_COUNSELOR_PASSWORD')]:
            h.login(user, passwords[key])
        h.check(h.db('USE student_mental; SELECT COUNT(*) FROM sys_user;').stdout.strip() == '3',
                'configured empty database creates three accounts and each can log in')
        result = h.api('POST', '/auth/login', {'username': 'student', 'password': passwords['DEFAULT_STUDENT_PASSWORD'] + 'x'})
        h.check(result['code'] == 1003, 'login rejects a password that extends a valid 72-byte password')
        before = accounts()
        stop(app, log); app = log = None

        app, log = start_app(False, 'existing')
        h.wait_for(lambda: h.api('GET', '/auth/me')['code'] == 401, app, '已有账号后端')
        h.check(accounts() == before, 'existing accounts and password hashes survive restart without initial passwords')
        h.login('admin', passwords['DEFAULT_ADMIN_PASSWORD'])
        h.check(True, 'existing administrator can log in after restart')
        registration_codes = []
        for index in range(6):
            body = {'username': f'fictional-register-{index}', 'password': 'ExampleRegistration-123',
                    'realName': '隔离测试', 'studentNo': f'fictional-no-{index}'}
            request = urllib.request.Request(h.BASE + '/auth/register',
                data=json.dumps(body).encode('utf-8'), method='POST',
                headers={'Content-Type': 'application/json', 'X-Forwarded-For': f'198.51.100.{index+1}'})
            with urllib.request.urlopen(request, timeout=12) as response:
                registration_codes.append(json.load(response)['code'])
        h.check(registration_codes[:5] == [200] * 5 and registration_codes[5] == 1005,
                f'changing client-supplied forwarded addresses cannot bypass registration rate limit; codes={registration_codes}')
        login_codes = []
        for index in range(30):
            body = {'username': 'fictional-unknown', 'password': 'ExampleBadPassword-123'}
            request = urllib.request.Request(h.BASE + '/auth/login', data=json.dumps(body).encode('utf-8'),
                method='POST', headers={'Content-Type': 'application/json',
                'X-Forwarded-For': f'198.51.100.{index+1}'})
            with urllib.request.urlopen(request, timeout=12) as response:
                login_codes.append(json.load(response)['code'])
        h.check(login_codes[:29] == [1003] * 29 and login_codes[29] == 1005,
                'login attempts share the direct peer limit even when forwarded headers change')
        h.check(h.api('POST', '/auth/login', {'username': 'admin', 'password': passwords['DEFAULT_ADMIN_PASSWORD']})['code'] == 1005,
                'successful credentials are also subject to the same peer limit')
        (h.RUN / 'result.json').write_text(json.dumps({'total': len(h.checks), 'checks': h.checks}, indent=2), encoding='utf-8')
        print(f'COMPLETED: {len(h.checks)} checks. Artifacts: {h.RUN}', flush=True)
    finally:
        stop(app, log)
        if lock_process and lock_process.poll() is None:
            lock_process.terminate(); lock_process.wait(timeout=10)
        if server and server.poll() is None:
            if verified_server:
                h.mysql('SHUTDOWN;', required=False)
            else:
                server.terminate()
            try: server.wait(timeout=20)
            except subprocess.TimeoutExpired:
                server.terminate(); server.wait(timeout=10)
        print('Isolated services stopped.', flush=True)

if __name__ == '__main__':
    main()
