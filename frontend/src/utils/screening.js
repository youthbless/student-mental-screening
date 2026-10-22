export const DURATION_OPTIONS = [
  ['NOT_PROVIDED', '未提供'], ['DECLINED', '不愿回答'], ['UNSURE', '不确定'],
  ['NO_DISTRESS', '目前没有明显困扰'], ['UNDER_TWO_WEEKS', '少于两周'],
  ['TWO_WEEKS_TO_MONTH', '两周至一个月'], ['ONE_TO_THREE_MONTHS', '一个月至三个月'], ['OVER_THREE_MONTHS', '超过三个月']
]
export const IMPACT_OPTIONS = [
  ['NOT_PROVIDED', '未提供'], ['DECLINED', '不愿回答'], ['UNSURE', '不确定'],
  ['NONE', '没有明显影响'], ['MILD', '轻微影响，日常活动仍可进行'],
  ['MODERATE', '明显影响，学习或日常活动有困难'], ['SEVERE', '严重影响，部分日常活动难以进行']
]
export const HELP_OPTIONS = [
  ['NOT_PROVIDED', '未提供'], ['DECLINED', '不愿回答'], ['UNSURE', '暂不确定'], ['YES', '希望得到人工帮助'], ['NO', '暂不需要']
]
export const FOCUS_TEXT = {
  INCOMPLETE: '本轮未完成', BELOW_CUTOFFS: '未达到两项提示界值', DEPRESSION: '抑郁症状需关注',
  ANXIETY: '焦虑症状需关注', BOTH: '两方面均需关注'
}
export const REVIEW_TEXT = {
  DEPRESSION_CUTOFF: 'PHQ-9 达到提示界值', ANXIETY_CUTOFF: 'GAD-7 达到提示界值',
  SAFETY_ITEM: '安全关注项非零', FUNCTIONAL_IMPACT: '自报明显学习生活影响', HELP_REQUESTED: '主动表达求助意愿'
}
export function contextText(field, value) {
  if (!value || value === 'NOT_PROVIDED') return '未提供'
  if (value === 'DECLINED') return '未提供（不愿回答）'
  const options = { duration: DURATION_OPTIONS, impact: IMPACT_OPTIONS, helpSeeking: HELP_OPTIONS }[field] || []
  return options.find(([code]) => code === value)?.[1] || '未提供'
}
export function severityText(value) {
  return { NONE: '无或极轻', MILD: '轻度', MODERATE: '中度', MODERATELY_SEVERE: '中重度', SEVERE: '重度' }[value] || '未记录'
}
