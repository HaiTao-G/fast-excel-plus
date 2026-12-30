<script setup lang="ts">
import DefaultTheme from 'vitepress/theme'
import { computed } from 'vue'
import { useData, useRoute, withBase } from 'vitepress'

const { Layout } = DefaultTheme
const { frontmatter, theme, lang } = useData()
const route = useRoute()

interface BreadcrumbItem {
  text: string
  link?: string
}

interface SidebarNode {
  text?: string
  link?: string
  items?: SidebarNode[]
}

const isEn = computed(() => (lang.value || '').toLowerCase().startsWith('en'))

const normalizePath = (p: string) =>
  p.replace(/\.html$/, '').replace(/\/index$/, '').replace(/\/$/, '') || '/'

const stripIcon = (text: string) =>
  text.replace(/^[^\u4e00-\u9fa5A-Za-z0-9@]+\s*/, '')

function findTrail(
  nodes: SidebarNode[],
  currentPath: string,
  homeLabel: string,
  homeLink: string,
  parents: string[] = [],
): BreadcrumbItem[] | null {
  for (const node of nodes) {
    if (node.link) {
      const normalizedLink = normalizePath(withBase(node.link))
      const rawLink = normalizePath(node.link)
      if (currentPath === normalizedLink || currentPath.endsWith(rawLink)) {
        const trail: BreadcrumbItem[] = [{ text: homeLabel, link: homeLink }]
        for (const p of parents) {
          trail.push({ text: p })
        }
        trail.push({ text: stripIcon(node.text || '') })
        return trail
      }
    }
    if (node.items?.length) {
      const found = findTrail(node.items, currentPath, homeLabel, homeLink, [...parents, node.text || ''])
      if (found) return found
    }
  }
  return null
}

const breadcrumbs = computed<BreadcrumbItem[]>(() => {
  if (frontmatter.value.layout === 'home') return []
  const sidebar = theme.value.sidebar
  if (!Array.isArray(sidebar)) return []
  const homeLabel = isEn.value ? 'Home' : '首页'
  const homeLink = withBase(isEn.value ? '/en/' : '/')
  return findTrail(sidebar as SidebarNode[], normalizePath(route.path), homeLabel, homeLink) ?? []
})
</script>

<template>
  <Layout>
    <template #doc-before>
      <nav v-if="breadcrumbs.length" class="fep-breadcrumb" :aria-label="isEn ? 'Breadcrumb' : '面包屑导航'">
        <template v-for="(crumb, idx) in breadcrumbs" :key="idx">
          <span v-if="idx > 0" class="fep-breadcrumb-sep">/</span>
          <a v-if="crumb.link" :href="crumb.link" class="fep-breadcrumb-link">{{ crumb.text }}</a>
          <span v-else :class="idx === breadcrumbs.length - 1 ? 'fep-breadcrumb-current' : 'fep-breadcrumb-group'">
            {{ crumb.text }}
          </span>
        </template>
      </nav>
    </template>
  </Layout>
</template>
