import { Trans } from "@lingui/react/macro"
import { ActionIcon, Tooltip } from "@mantine/core"
import { TbExternalLink } from "react-icons/tb"
import { Constants } from "@/app/constants"
import { markEntry } from "@/app/entries/thunks"
import { useAppDispatch } from "@/app/store"
import type { Entry } from "@/app/types"

export function OpenExternalLink(
    props: Readonly<{
        entry: Entry
        tabIndex?: number
    }>
) {
    const dispatch = useAppDispatch()
    const onClick = (e: React.MouseEvent) => {
        e.stopPropagation()
        dispatch(
            markEntry({
                entry: props.entry,
                read: true,
            })
        )
    }

    return (
        <Tooltip label={<Trans>Open link</Trans>} openDelay={Constants.tooltip.delay}>
            <ActionIcon
                component="a"
                href={props.entry.url}
                target="_blank"
                rel="noreferrer"
                onClick={onClick}
                variant="transparent"
                c="dimmed"
                tabIndex={props.tabIndex}
            >
                <TbExternalLink size={18} />
            </ActionIcon>
        </Tooltip>
    )
}
