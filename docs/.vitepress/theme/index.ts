import DefaultTheme from 'vitepress/theme'
import type { Theme } from 'vitepress'
import Layout from './Layout.vue'
import HomeContent from './components/HomeContent.vue'
import FeatureFinder from './components/FeatureFinder.vue'
import './custom.css'

export default {
  extends: DefaultTheme,
  Layout,
  enhanceApp({ app }) {
    app.component('HomeContent', HomeContent)
    app.component('FeatureFinder', FeatureFinder)
  },
} satisfies Theme
