package com.sms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 量表题目（题干 + 选项）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Question {

    private int index;

    private String text;

    private List<String> options;
}
