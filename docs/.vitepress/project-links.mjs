import metadata from '../package.json' with { type: 'json' }
import { isHistoricalSource } from './search-shared.mjs'

export const siteBase = new URL(metadata.homepage).pathname

export function searchRoute(id) {
  const path = id.split('#')[0]
  return (path.startsWith(siteBase) ? path.slice(siteBase.length - 1) : path).replace(/\.html$/, '')
}

export function publishedLink(url) {
  return url
    .replace(/^\/fcitx5-android\//, siteBase)
    .replace(/^https:\/\/sandyyur\.github\.io\/fcitx5-android(?=[/?#]|$)/i, metadata.homepage.slice(0, -1))
    .replace(/^https:\/\/sandyyur\.github\.io\/f5a-see-me(?=[/?#]|$)/i, 'https://sandyyur.github.io/ZzG-see-me')
    .replace(/^https:\/\/github\.com\/SandyYuR\/f5a-see-me(?=[/?#]|$)/i, 'https://github.com/SandyYuR/ZzG-see-me')
    .replace(/^https:\/\/github\.com\/SandyYuR\/fcitx5-android(?=[/?#]|$)/i, 'https://github.com/SandyYuR/Zhongzhou-Goose')
    .replace(/^(https:\/\/github\.com\/SandyYuR\/Zhongzhou-Goose\/(?:tree|blob)\/)fx-rime-only(?=[/?#]|$)/i, '$1Zhongzhou-Goose')
}

export function preserveArchivedLinks(md) {
  md.core.ruler.push('archived_project_links', ({ env, tokens }) => {
    if (!isHistoricalSource(env.relativePath ?? '')) return
    function update(token) {
      if (token.type === 'link_open' || token.type === 'image') {
        const attribute = token.type === 'image' ? 'src' : 'href'
        const url = token.attrGet(attribute)
        if (url) token.attrSet(attribute, publishedLink(url.replace(/^\/fcitx5-android\//, '/')))
      } else if (token.type === 'html_inline' || token.type === 'html_block') {
        token.content = token.content.replace(/(\b(?:href|src)=["'])([^"']+)/gi,
          (_, attribute, url) => attribute + publishedLink(url))
      }
      token.children?.forEach(update)
    }
    tokens.forEach(update)
  })
}
