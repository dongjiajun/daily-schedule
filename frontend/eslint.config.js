import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import tseslint from 'typescript-eslint'
import { defineConfig, globalIgnores } from 'eslint/config'

export default defineConfig([
  globalIgnores(['dist', 'src/api/**/*.gen.ts', 'src/api/**/*.gen.tsx']),
  {
    files: ['**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended,
      tseslint.configs.recommended,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
    ],
    languageOptions: {
      globals: globals.browser,
    },
  },
  {
    files: ['src/modules/**/routes.tsx'],
    rules: {
      // 路由配置文件导出 RouteObject[] 并伴随 lazy() 页面声明，不参与 React Fast Refresh 组件热替换边界
      'react-refresh/only-export-components': 'off',
    },
  },
  // [engineering-guardrails] 模块边界隔离（core/layout/pages/App 不得直引 modules/*；modules/* 间零直连）
  {
    files: [
      'src/core/**/*.{ts,tsx}',
      'src/components/layout/**/*.{ts,tsx}',
      'src/pages/**/*.{ts,tsx}',
      'src/App.tsx',
    ],
    rules: {
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            {
              group: ['@/modules/*', '**/modules/*'],
              message: '[engineering-guardrails] core/layout/pages/App 不得直接导入 modules/*，请通过 ModuleRegistry 或 eventBus 通信。',
            },
          ],
        },
      ],
    },
  },
  ...(['calendar', 'pet', 'todo']).map((mod) => {
    const others = ['calendar', 'pet', 'todo'].filter((m) => m !== mod)
    return {
      files: [`src/modules/${mod}/**/*.{ts,tsx}`],
      rules: {
        'no-restricted-imports': [
          'error',
          {
            patterns: [
              {
                group: others.flatMap((other) => [
                  `@/modules/${other}`,
                  `@/modules/${other}/*`,
                  `**/modules/${other}`,
                  `**/modules/${other}/*`,
                  `../${other}`,
                  `../${other}/*`,
                  `../../${other}`,
                  `../../${other}/*`,
                ]),
                message: `[engineering-guardrails] modules/${mod} 不得直接导入其他业务模块，请通过 core/lib/eventBus 通信。`,
              },
            ],
          },
        ],
      },
    }
  }),
])
