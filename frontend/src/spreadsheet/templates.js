import { address, columnCount, rowCount } from './cells.js'

export const templates = [
  { id: 'blank', title: '空白表格', rows: [] },
  {
    id: 'project',
    title: '项目进度表',
    rows: [
      ['任务名称', '负责人', '优先级', '开始日期', '截止日期', '状态', '进度'],
      ['需求梳理', '林一', '高', '06/01', '06/03', '已完成', '100%'],
      ['原型设计', '周然', '高', '06/04', '06/07', '已完成', '100%'],
      ['视觉设计', '夏禾', '中', '06/08', '06/14', '进行中', '75%'],
      ['功能开发', '宋雨', '高', '06/10', '06/24', '进行中', '40%'],
      ['验收测试', '林一', '中', '06/25', '06/28', '未开始', '0%'],
    ],
  },
  {
    id: 'budget',
    title: '收支预算表',
    rows: [
      ['项目', '预算', '实际支出', '结余', '备注'],
      ['设备', 12500, 11400, '=B2-C2', '显示器与配件'],
      ['软件', 3200, 2900, '=B3-C3', '年度订阅'],
      ['交通', 2400, 1700, '=B4-C4', '差旅'],
      ['活动', 6000, 5600, '=B5-C5', '团队活动'],
      ['合计', '=SUM(B2:B5)', '=SUM(C2:C5)', '=SUM(D2:D5)'],
    ],
  },
  {
    id: 'sales',
    title: '销售统计表',
    rows: [
      ['月份', '订单数', '销售额', '成本', '利润'],
      ['1 月', 128, 36200, 14500, '=C2-D2'],
      ['2 月', 145, 38100, 15800, '=C3-D3'],
      ['3 月', 162, 42300, 17500, '=C4-D4'],
      ['4 月', 210, 57400, 22000, '=C5-D5'],
      ['合计', '=SUM(B2:B5)', '=SUM(C2:C5)', '=SUM(D2:D5)', '=SUM(E2:E5)'],
    ],
  },
  {
    id: 'content',
    title: '内容日历',
    rows: [
      ['选题', '渠道', '编辑', '发布日期', '状态'],
      ['新品预告', '公众号', '林一', '05/06', '已发布'],
      ['幕后故事', '小红书', '周然', '05/08', '审核中'],
      ['使用指南', '官网', '夏禾', '05/12', '待排版'],
    ],
  },
  {
    id: 'team',
    title: '团队通讯录',
    rows: [
      ['姓名', '部门', '职位', '邮箱'],
      ['林一', '产品部', '产品经理', 'lin@example.com'],
      ['夏禾', '设计部', '设计师', 'xia@example.com'],
      ['宋雨', '研发部', '工程师', 'song@example.com'],
    ],
  },
]

export function templateData(template) {
  const cells = new Map()
  const formats = new Map()
  template.rows.forEach((row, r) =>
    row.forEach((value, c) => {
      const key = address(r + 1, c + 1)
      cells.set(key, String(value))
      if (r === 0) formats.set(key, { bold: true, fill: '#edf1ff' })
      if (row[0] === '合计') formats.set(key, { bold: true, fill: '#f3f4f6' })
    }),
  )
  return { cells, formats }
}

export async function importSheet(file) {
  const { read, utils } = await import('@e965/xlsx')
  // Excel formulas without cached results are returned as stubs.
  const book = read(await file.arrayBuffer(), {
    sheets: 0,
    raw: true,
    sheetRows: rowCount + 1,
    sheetStubs: true,
  })
  const sheet = book.Sheets[book.SheetNames[0]]
  if (!sheet?.['!ref']) throw new Error('工作表为空')
  const { e } = utils.decode_range(sheet['!fullref'] || sheet['!ref'])
  if (e.r >= rowCount || e.c >= columnCount)
    throw new Error(`仅支持 ${rowCount} 行、${columnCount} 列以内的表格`)
  const cells = new Map()
  for (let r = 1; r <= e.r + 1; r++) {
    for (let c = 1; c <= e.c + 1; c++) {
      const key = address(r, c)
      const cell = sheet[key]
      if (cell?.f) cells.set(key, `=${cell.f}`)
      else if (cell && cell.t !== 'z') cells.set(key, String(cell.v ?? ''))
    }
  }
  return { cells }
}
