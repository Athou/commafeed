import { msg } from "@lingui/core/macro"
import { Box, Center, Divider, Group } from "@mantine/core"
import type { ReactNode } from "react"
import {
    TbArrowDown,
    TbArrowUp,
    TbChecks,
    TbExternalLink,
    TbEye,
    TbEyeOff,
    TbRefresh,
    TbSettings,
    TbSortAscending,
    TbSortDescending,
    TbUser,
} from "react-icons/tb"
import {
    markAllAsReadWithConfirmationIfRequired,
    reloadEntries,
    selectNextEntry,
    selectPreviousEntry,
} from "@/app/entries/thunks"
import { useAppDispatch, useAppSelector } from "@/app/store"
import { changeSettings } from "@/app/user/thunks"
import { ActionButton } from "@/components/ActionButton"
import { Loader } from "@/components/Loader"
import { useActionButton } from "@/hooks/useActionButton"
import { useBrowserExtension } from "@/hooks/useBrowserExtension"
import { useMobile } from "@/hooks/useMobile"
import { EntrySearch } from "./EntrySearch"
import { ProfileMenu } from "./ProfileMenu"

function HeaderDivider() {
    return <Divider orientation="vertical" />
}

function HeaderToolbar(props: { children: ReactNode }) {
    const { spacing } = useActionButton()
    const mobile = useMobile("480px")
    return mobile ? (
        // on mobile use all available width
        <Box
            style={{
                width: "100%",
                display: "flex",
                justifyContent: "space-between",
            }}
            className="cf-toolbar"
        >
            {props.children}
        </Box>
    ) : (
        <Group gap={spacing} wrap="nowrap" className="cf-toolbar">
            {props.children}
        </Group>
    )
}

const iconSize = 18

export function Header() {
    const settings = useAppSelector(state => state.user.settings)
    const profile = useAppSelector(state => state.user.profile)
    const { isBrowserExtensionPopup, openSettingsPage, openAppInNewTab } = useBrowserExtension()
    const dispatch = useAppDispatch()

    if (!settings) return <Loader />

    const toggleReadingMode = async () => {
        await dispatch(
            changeSettings({
                readingMode: settings.readingMode === "all" ? "unread" : "all",
            })
        )
        dispatch(reloadEntries())
    }

    const toggleReadingOrder = async () => {
        await dispatch(
            changeSettings({
                readingOrder: settings.readingOrder === "asc" ? "desc" : "asc",
            })
        )
        dispatch(reloadEntries())
    }

    return (
        <Center className="cf-toolbar-wrapper">
            <HeaderToolbar>
                <ActionButton
                    icon={<TbArrowUp size={iconSize} />}
                    label={msg`Previous`}
                    onClick={async () =>
                        await dispatch(
                            selectPreviousEntry({
                                expand: true,
                                markAsRead: true,
                                scrollToEntry: true,
                            })
                        )
                    }
                />
                <ActionButton
                    icon={<TbArrowDown size={iconSize} />}
                    label={msg`Next`}
                    onClick={async () =>
                        await dispatch(
                            selectNextEntry({
                                expand: true,
                                markAsRead: true,
                                scrollToEntry: true,
                            })
                        )
                    }
                />

                <HeaderDivider />

                <ActionButton
                    icon={<TbRefresh size={iconSize} />}
                    label={msg`Refresh`}
                    onClick={async () => await dispatch(reloadEntries())}
                />
                <ActionButton
                    icon={<TbChecks size={iconSize} />}
                    label={msg`Mark all as read`}
                    onClick={() => dispatch(markAllAsReadWithConfirmationIfRequired())}
                />

                <HeaderDivider />

                <ActionButton
                    icon={settings.readingMode === "all" ? <TbEye size={iconSize} /> : <TbEyeOff size={iconSize} />}
                    label={settings.readingMode === "all" ? msg`All` : msg`Unread`}
                    onClick={toggleReadingMode}
                />
                <ActionButton
                    icon={
                        settings.readingOrder === "asc" ? (
                            <TbSortAscending size={iconSize} />
                        ) : (
                            <TbSortDescending size={iconSize} />
                        )
                    }
                    label={settings.readingOrder === "asc" ? msg`Asc` : msg`Desc`}
                    onClick={toggleReadingOrder}
                />

                <EntrySearch />

                <HeaderDivider />

                <ProfileMenu control={<ActionButton icon={<TbUser size={iconSize} />} label={profile?.name} />} />

                {isBrowserExtensionPopup && (
                    <>
                        <HeaderDivider />

                        <ActionButton
                            icon={<TbSettings size={iconSize} />}
                            label={msg`Extension options`}
                            onClick={() => openSettingsPage()}
                        />
                        <ActionButton
                            icon={<TbExternalLink size={iconSize} />}
                            label={msg`Open CommaFeed`}
                            onClick={() => openAppInNewTab()}
                        />
                    </>
                )}
            </HeaderToolbar>
        </Center>
    )
}
