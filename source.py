"""请使用nuitka或Cython打包此程序；未经允许禁止使用"""
import json
import os
import sys
from random import shuffle
from sys import exit as sys_exit
import sqlite3
from datetime import datetime as dt
from pynput import keyboard
from msvcrt import kbhit,getch
from openai import OpenAI,APIConnectionError

IGNORED_KEYS = {
    # 修饰键 (Modifier Keys)
    keyboard.Key.ctrl, keyboard.Key.ctrl_l, keyboard.Key.ctrl_r,
    keyboard.Key.alt, keyboard.Key.alt_l, keyboard.Key.alt_r, keyboard.Key.alt_gr,
    keyboard.Key.shift, keyboard.Key.shift_l, keyboard.Key.shift_r,
    keyboard.Key.cmd, keyboard.Key.cmd_l, keyboard.Key.cmd_r,  # Win / Command 键
    keyboard.Key.caps_lock,keyboard.Key.tab
}

def _app_dir() -> str:
    """程序资源所在目录：打包后为 exe 所在目录，源码运行时为脚本目录。"""
    if "__compiled__" in globals():
        # 打包后 __file__ 与 sys.executable 指向 onefile 解压的临时目录，不可用；
        # containing_dir 为 Nuitka 记录的二进制所在目录。
        containing = getattr(globals()["__compiled__"], "containing_dir", None)
        if containing:
            return containing
        return os.path.dirname(os.path.abspath(sys.argv[0]))
    return os.path.dirname(os.path.abspath(__file__))

APP_DIR = _app_dir()
DB_PATH = os.path.join(APP_DIR, 'database.db')
USER_DB_PATH = os.path.join(APP_DIR, 'user_data.db')
PROMPT_OVERRIDE = os.path.join(APP_DIR, 'prompt_override.txt')
ANALYSIS_FILE = os.path.join(APP_DIR, 'analysis.md')

class Database:
    def __init__(self):
        self.start_time = None
        self.db_conn = sqlite3.connect(DB_PATH)
        self.db_cur = self.db_conn.cursor()
        self.user_conn = sqlite3.connect(USER_DB_PATH,autocommit=True)
        self.user_cur = self.user_conn.cursor()
        self.user_cur.execute('''CREATE TABLE IF NOT EXISTS user_data(
                                subject_id INTEGER PRIMARY KEY AUTOINCREMENT,
                                done TEXT,
                                wrong TEXT)''')
        self.user_cur.execute(f'''CREATE TABLE IF NOT EXISTS misc(
                                        id INTEGER PRIMARY KEY CHECK (id = 1),
                                        call_count INTEGER,
                                        api_key TEXT,
                                        url TEXT,
                                        model TEXT)''')
        self.user_cur.execute(f'''INSERT INTO misc (id, call_count,api_key,url,model)
VALUES (1, 0,'','','')
ON CONFLICT(id) DO NOTHING;''')
        self.db = None
        self.rand_list = []
        self.subject_name = ""
        self.wrong = []
        self.test_count = []  # 考试题数量
        self.score_val = []  # 类型分值
        self.point = 0
        self.sg = 0
        self.mt = 0
        self.other = 0
        self.data = {'done': [], 'wrong': []}
        self.type = 0

    def selector(self):
        self.db_cur.execute('''SELECT system_version FROM metadata''')
        print(f"------{self.db_cur.fetchone()[0]}------")
        self.user_cur.execute("SELECT call_count FROM misc")
        print("################################")
        print(f"# 大模型解析服务已为您服务{self.user_cur.fetchone()[0]}次 #")
        print("################################")
        candidate = []
        self.db_cur.execute("SELECT id,title,test_count,score_val FROM table_headers")
        for row in self.db_cur:
            print(f"{row[0]}.{row[1]}")  # 输出课程名称
            candidate.append(int(row[0]))
        temp = int(input())
        self.type = temp if temp in candidate else sys_exit(1)
        self.db_cur.execute('SELECT title,test_count,score_val FROM table_headers WHERE id=?', (self.type,))
        temp = self.db_cur.fetchone()
        name0 = temp[0]
        self.test_count = json.loads(temp[1])
        self.score_val = json.loads(temp[2])
        self.db_cur.execute(f"SELECT * FROM `{name0}`")
        self.db = self.db_cur.fetchall()
        temp = self.user_cur.execute(f'SELECT done,wrong FROM user_data WHERE subject_id = {self.type}').fetchone()

        try:
            self.data = {'done': json.loads(temp[0]), 'wrong': json.loads(temp[1])}
        except TypeError:
            self.user_cur.execute(f"INSERT INTO user_data VALUES({self.type},'[]','[]')")
            self.data = {'done': [], 'wrong': []}
        self.shuffle()

    def shuffle(self):
        new_db = []
        for item in self.db:
            item = list(item)  # ← 关键：临时转成 list
            option_keys = [4, 5, 6, 7]
            # 获取正确答案内容
            if item[8] != '':
                option_keys.append(8)
            if item[2] == 2:
                correct_contents = [item[3 + ans] for ans in json.loads(item[9])]
            elif item[2] == 4:
                new_db.append(tuple(item))
                continue
            else:
                correct_contents = [item[3 + int(item[9])]]
            if item[2] == 3:
                item[9] = int(item[9])
                new_db.append(tuple(item))
                continue
            else:
                try:
                    all_options = [item[key] for key in option_keys]
                except IndexError:  # tuple 只能抛 IndexError
                    print(f'错误：index={item[0]}')
                    sys_exit()
            shuffle(all_options)

            # 更新选项
            for key, option in zip(option_keys, all_options):
                item[key] = option

            # 更新答案
            if item[2] == 2:
                item[9] = [all_options.index(content) + 1 for content in correct_contents]
                item[9].sort()
            else:
                item[9] = all_options.index(correct_contents[0]) + 1

            new_db.append(tuple(item))  # ← 修改完成后再转回 tuple

        self.db = tuple(new_db)

    def save(self, option, index):
        if option == 1:
            if index + 1 in self.data['wrong']:
                self.data['wrong'].remove(index + 1)
                self.data['done'].append(index)
            elif index not in self.data['done']:
                self.data['done'].append(index)
        elif option == 0 and index + 1 not in self.data['wrong']:
            self.data['wrong'].append(index + 1)
        self.user_cur.execute('UPDATE user_data SET done=?,wrong=? WHERE subject_id=?', (json.dumps(self.data['done']), json.dumps(self.data['wrong']), self.type))

    def printf(self, index):
        print(self.db[index][3])
        if self.db[index][2] < 4:
            print(f"A:{self.db[index][4]}")
            print(f"B:{self.db[index][5]}")
            if self.db[index][2] < 3:
                print(f"C:{self.db[index][6]}")
                print(f"D:{self.db[index][7]}")
        if self.db[index][8]!="":
            print(f"E:{self.db[index][8]}")

    def sequence(self, shuffle_var: bool, skip: bool):
        for i in range(0, len(self.db)):
            if self.db[i][0] - 1 not in self.data['done']:
                self.rand_list.append(i)
        if shuffle_var:
            shuffle(self.rand_list)
        self.do(skip=skip)

    def query(self, item: dict):
        print("解析生成中……\n按Ctrl+C跳过")
        from cryptography.fernet import Fernet, InvalidToken
        cipher = Fernet(b'RFIRT77kbQZHBKIgj1cP6FV_brhfmozjam6pX4I1Lis=')
        try:
            self.user_cur.execute(f"SELECT api_key,url,model FROM misc")
            data = self.user_cur.fetchone()
            if data == ("","",""):
                raise FileNotFoundError
            base_url = data[1]
            model = data[2]
            try:
                api_key = cipher.decrypt(data[0].encode()).decode()
            except InvalidToken:
                print("api-key损坏，请重新输入！")
                raise FileNotFoundError
        except FileNotFoundError:
            print("当前版本仅支持deepseek-v4-flash，请输入您的api-key:", end='')
            api_key = input()
            model = "deepseek-v4-flash"
            base_url = "https://api.deepseek.com"
            encrypted = cipher.encrypt(api_key.encode())
            self.user_cur.execute('UPDATE misc SET api_key=?,url=?,model=?',(encrypted.decode(),base_url,model))

        client = OpenAI(
            api_key=api_key,
            base_url=base_url)
        tp = ""
        match item[2]:
            case 1:
                tp = "[单选题]"
            case 2:
                tp = "[多选题]"
            case 3:
                tp = "[判断题]"
            case 4:
                tp = "[填空题]"

        if item[2] == 2:
            correct_contents = [item[ans+3] for ans in item[9]]
        elif item[2] in [1, 3]:
            correct_contents = [item[item[9]+3]]
        else:
            correct_contents = item[9]
        if item[2] in [1, 2]:
            options = f"A:{item[4]}\nB:{item[5]}\nC:{item[6]}\nD:{item[7]}\n"
            if item[8]!='':
                options += f"E:{item[8]}\n"
        elif item[2] == 3:
            options = "A:对\nB:错\n"
        else:
            options = ""
        try:
            with open(PROMPT_OVERRIDE, 'r', encoding='utf-8') as f:
                hint = f.read().strip()
        except FileNotFoundError:
            hint = ""
        try:
            response = client.chat.completions.create(
                model=model,
                messages=[
                    {"role": "system",
                     "content": f"你是{self.subject_name}科目备考导师，当用户给出相关题目时，务必解释该题目每个选项的对错、并给出解题思路。{hint}使用Markdown格式输出，但不要输出表格。"},
                    {"role": "user", "content": f"题目：{tp}{item[3]}\n{options}答案：{correct_contents}"},
                ],
                stream=False,
                reasoning_effort="high"
            )
        except KeyboardInterrupt:
            return
        except APIConnectionError:
            print('网络连接错误，已跳过生成！')
            print('按任意键继续...')
            with keyboard.Events() as events:
                for event in events:
                    if event.key == keyboard.Key.esc:
                        raise KeyboardInterrupt
                    elif isinstance(event, keyboard.Events.Press):
                        if event.key not in IGNORED_KEYS:
                            break
            return
        print('\033[2J\033[3J\033[H', end='')
        self.user_cur.execute('UPDATE misc SET call_count = call_count + 1;')
        print(tp, end='')
        self.printf(item[0] - 1)
        from rich.console import Console
        from rich.markdown import Markdown
        print(f"\n\nAI解析如下:")
        console = Console()
        md = Markdown(response.choices[0].message.content)
        console.print(md, crop=False, overflow="fold")
        print('\n\n按F5保存答案至analysis.md')
        print('按任意键继续...')
        with keyboard.Events() as events:
            for event in events:
                if event.key == keyboard.Key.esc:
                    raise KeyboardInterrupt
                elif event.key == keyboard.Key.f5:
                    with open(ANALYSIS_FILE,'a',encoding='utf-8') as f:
                        f.write(f"\n## 题目：\n{tp}{item[3]}\n{options}\n")
                        f.write(f"## 解析：\n{response.choices[0].message.content}")
                        break
                elif isinstance(event, keyboard.Events.Press):
                    if event.key not in IGNORED_KEYS:
                        break

    def single(self, index):
        print("按Esc退出")
        ans = None
        with keyboard.Events() as events:
            for event in events:
                if event.key == keyboard.Key.esc:
                    raise KeyboardInterrupt
                elif isinstance(event, keyboard.Events.Press):
                    if event.key not in IGNORED_KEYS:
                        ans = event.key
                        break

        ans = format(ans)
        if ans == "'a'" or ans == '<97>':
            ans = 'A'
        elif ans == "'b'" or ans == '<98>':
            ans = 'B'
        elif ans == "'c'" or ans == '<99>':
            ans = 'C'
        elif ans == "'d'" or ans == '<100>':
            ans = 'D'
        elif ans == "'e'" or ans == '<101>':
            ans = 'E'
        par = self.judge(ans)
        if par != self.db[index][9]:
            self.false_handler(index)
            self.sg += 1
        else:
            self.point += self.score_val[0] if self.db[index][2] == 1 else self.score_val[2]  # 得分添加json定义的单选/判断分值
            print("\033[1;32m正确\033[0m")
            self.save(1, index)
        while kbhit():
            getch()

    def multiple(self, index):
        while kbhit():
            getch()
        ans = input("请输入选项:")
        ans = ans.upper()
        if len(ans) != len(self.db[index][9]):
            self.false_handler(index)
            self.mt += 1
            return
        flag = 0
        for i in ans:
            par = self.judge(i)
            if par not in self.db[index][9]:
                self.false_handler(index)
                self.mt += 1
                flag = 1
                break
        if flag != 1:
            self.point += self.score_val[1]  # 得分添加json定义的多选分值
            print("\033[1;32m正确\033[0m")
            self.save(1, index)

    @staticmethod
    def answer_convert(i, word):
        match i:
            case 1:
                word.append('A')
            case 2:
                word.append('B')
            case 3:
                word.append('C')
            case 4:
                word.append('D')
            case 5:
                word.append('E')
        return word

    def false_handler(self, index, skip: bool = False):
        word = []
        if self.db[index][2] == 2:
            for i in self.db[index][9]:
                self.answer_convert(i, word)
        if self.db[index][2] == 4:
            word = self.db[index][9]
        else:
            self.answer_convert(self.db[index][9], word)
        print(f"\033[1;31m答案{word}\033[0m")
        self.save(0, index)
        if skip:
            print("按Esc以退出")
            with keyboard.Events() as events:
                for event in events:
                    if event.key == keyboard.Key.esc:
                        raise KeyboardInterrupt
                    elif isinstance(event, keyboard.Events.Press):
                        if event.key not in IGNORED_KEYS:
                            break
        else:
            print("按F1查看AI解析\n按Esc键退出\n按其他键开始下一道")
            with keyboard.Events() as events:
                for event in events:
                    if event.key == keyboard.Key.esc:
                        raise KeyboardInterrupt
                    elif event.key == keyboard.Key.f1:
                        self.query(self.db[index])
                        break
                    elif isinstance(event, keyboard.Events.Press):
                        if event.key not in IGNORED_KEYS:
                            break

        print('\033[2J\033[3J\033[H', end='')

    def rand_gen(self):
        """ 从全部没做过的试题集内选每种类型题的一半 """
        sg = []  # 单选题集合
        mt = []  # 多选题集合
        sl = []  # 判断题集合
        fb = []  # 填空题集合
        for i in self.test_count:
            print(i)

        for item in self.db:
            if item[0] - 1 not in self.data['done']:
                match item[2]:
                    case 1:
                        sg.append(int(item[0]) - 1)
                    case 2:
                        mt.append(int(item[0]) - 1)
                    case 3:
                        sl.append(int(item[0]) - 1)
                    case 4:
                        fb.append(int(item[0]) - 1)
        if len(sg) > 0:
            shuffle(sg)
            self.rand_list += sg[0:int(self.test_count[0])]
        if len(mt) > 0:
            shuffle(mt)
            self.rand_list += mt[0:int(self.test_count[1])]
        if len(sl) > 0:
            shuffle(sl)
            self.rand_list += sl[0:int(self.test_count[2])]
        if len(fb) > 0:
            shuffle(fb)
            self.rand_list += fb[0:int(self.test_count[3])]
        print("题目已生成")
        self.do(test=True)

    def wrong_sequence(self):
        wrong_data = self.data['wrong']
        for data in wrong_data:
            self.rand_list.append(int(data) - 1)
        self.do()

    @staticmethod
    def judge(ans):
        if ans == 'A' or ans == '1':
            par = 1
            print("\033[1;33m您的选择：A\033[0m")
        elif ans == 'B' or ans == '2':
            par = 2
            print("\033[1;33m您的选择：B\033[0m")
        elif ans == 'C' or ans == '3':
            par = 3
            print("\033[1;33m您的选择：C\033[0m")
        elif ans == 'D' or ans == '4':
            par = 4
            print("\033[1;33m您的选择：D\033[0m")
        elif ans == 'E' or ans == '5':
            par = 5
            print("\033[1;33m您的选择：E\033[0m")
        else:
            par = 0
            print("\033[1;31m您的选择：[无效]\033[0m")
        return par

    def do(self, test=False, skip=False):
        j = 0
        self.start_time = dt.now()
        try:
            for index in self.rand_list:
                j += 1
                print(f"{j}/{len(self.rand_list)}   序号：{self.db[index][0]}  章节：{self.db[index][1]}")
                match self.db[index][2]:
                    case 1:
                        print("[单选题]", end='')
                    case 2:
                        print("[\033[1;6;33m多选题\033[0m]", end='')
                    case 3:
                        print("[\033[1;34m判断题\033[0m]", end='')
                    case 4:
                        print("[\033[1;35m填空题\033[0m]", end='')
                self.printf(index)
                if skip:
                    self.false_handler(index, skip)
                    continue
                if self.db[index][2] in [1, 3]:
                    self.single(index)
                elif self.db[index][2] == 2:
                    self.multiple(index)
                else:
                    self.fill_blank(index)
                print('\033[2J\033[3J\033[H', end='')
        except KeyboardInterrupt:
            return j - 2
        finally:
            self.result(test)
        return -10

    def fill_blank(self, index):
        while kbhit():
            getch()
        ans = input("请输入答案，多个空用空格隔开：")
        if ans in self.db[index][9]:
            self.point += self.score_val[3]  # 得分添加json定义的填空分值
            print("\033[1;32m正确\033[0m")
            self.save(1, index)
        else:
            self.false_handler(index)
            self.other += 1

    def result(self, test_mode=False):
        end_time = dt.now()
        diff = end_time - self.start_time
        if test_mode:
            ok = 0
            for i in range(len(self.test_count)):
                ok += self.test_count[i] * self.score_val[i]
            if self.point < ok * 0.9:
                print("\033[1;31m很遗憾，考试不合格\033[0m")
            else:
                print("\033[1;32m恭喜您，考试合格\033[0m")
        print(
            f"您的最终得分：{self.point},其中错{self.sg}道单选，{self.mt}道多选，{self.other}道填空，用时{int(diff.seconds / 60):02}分{diff.seconds % 60:02}秒")
        print('按任意键继续...')
        with keyboard.Events() as events:
            for event in events:
                if event.key == keyboard.Key.esc:
                    raise KeyboardInterrupt
                elif isinstance(event, keyboard.Events.Press):
                    if event.key not in IGNORED_KEYS:
                        break

    def clear(self):
        self.data['done'] = []
        self.data['wrong'] = []
        self.user_cur.execute('UPDATE user_data SET done=?,wrong=? WHERE subject_id=?',
                            ('[]', '[]', self.type))
        print("已清除")


if __name__ == "__main__":
    try:
        root = Database()
        root.selector()
        print("1.顺序刷题")
        print("2.乱序刷题")
        print("3.错题集")
        print("4.模拟考试")
        print("5.背题模式")
        print("6.清除数据")
        a = input()
        match a:
            case '1':
                root.sequence(shuffle_var=False, skip=False)
            case '2':
                root.sequence(shuffle_var=True, skip=False)
            case '3':
                root.wrong_sequence()
            case '4':
                root.rand_gen()
            case '5':
                root.sequence(shuffle_var=False, skip=True)
            case '6':
                root.clear()
            case _:
                sys_exit(1)
    except KeyboardInterrupt:
        sys_exit(1)
