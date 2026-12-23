package com.example.quiz.interaction;

/**
 * 输入端口。
 *
 * 控制台实现基于 BufferedReader 的行输入；后续 Android 实现可以包装触摸、
 * 按钮或系统按键事件，只需实现同样的文本输入与语义按键。
 *
 * 约定：输入结束（EOF）或用户显式中断（控制台的 Esc）时抛出
 * {@link InputAbortedException}，由核心决定如何结算。
 */
public interface InputSource {

    /** 读取一行文本，用于菜单、多选题选项、填空题答案和 API Key。 */
    String readText();

    /** 读取一个语义按键，用于单选题/判断题、暂停/继续和 F1/F5 命令。 */
    InputKey readKey();
}
