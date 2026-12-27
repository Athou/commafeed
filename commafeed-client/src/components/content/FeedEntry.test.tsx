import { setupI18n } from "@lingui/core"
import { I18nProvider } from "@lingui/react"
import { MantineProvider } from "@mantine/core"
import { configureStore } from "@reduxjs/toolkit"
import { cleanup, render } from "@testing-library/react/pure"
import { Provider } from "react-redux"
import { afterEach, describe, expect, it } from "vitest"
import type { ExpendableEntry } from "@/app/entries/slice"
import { reducers, store } from "@/app/store"
import type { Settings } from "@/app/types"
import { FeedEntries } from "./FeedEntries"

const i18n = setupI18n({ locale: "en", messages: { en: {} } })
const headerDivider = ".cf-header-divider"
const footerDivider = ".cf-footer-divider"

describe("FeedEntry context menu boundary", () => {
    afterEach(cleanup)

    it.each([
        { expanded: true, customContextMenu: true },
        { expanded: true, customContextMenu: false },
        { expanded: false, customContextMenu: true },
    ])("expanded=$expanded, customContextMenu=$customContextMenu", ({ expanded, customContextMenu }) => {
        const initial = store.getState()
        const entry: ExpendableEntry = {
            id: "1",
            guid: "story",
            title: "Story",
            content: "Body",
            feedName: "News",
            tags: [],
            expanded,
            read: false,
            starred: false,
            markable: true,
            feedId: "2",
            feedLink: "",
            feedUrl: "",
            iconUrl: "",
            url: "https://example.org",
            rtl: false,
            date: 0,
            insertedDate: 0,
        }
        const testStore = configureStore({
            reducer: reducers,
            preloadedState: {
                ...initial,
                entries: { ...initial.entries, entries: [entry], hasMore: false },
                user: { ...initial.user, settings: { customContextMenu } as Settings },
            },
        })
        const { container } = render(
            <Provider store={testStore}>
                <I18nProvider i18n={i18n}>
                    <MantineProvider>
                        <FeedEntries />
                    </MantineProvider>
                </I18nProvider>
            </Provider>
        )

        expect(!!container.querySelector(headerDivider)).toBe(expanded && customContextMenu)
        expect(!!container.querySelector(footerDivider)).toBe(expanded)
    })
})
