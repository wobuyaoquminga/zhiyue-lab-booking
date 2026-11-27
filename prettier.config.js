export default {
  semi: false,
  singleQuote: true,
  printWidth: 100,
  plugins: ['prettier-plugin-java', 'prettier-plugin-sql', '@prettier/plugin-xml'],
  overrides: [
    { files: '*.java', options: { tabWidth: 4, printWidth: 110, trailingComma: 'none' } },
    { files: '*.sql', options: { language: 'mysql' } },
  ],
}
