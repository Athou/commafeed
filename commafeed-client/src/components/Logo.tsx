import { useMantineTheme } from "@mantine/core"
import { Constants } from "@/app/constants"

const logoOrange = "#f88a14"
const primaryFill = "var(--mantine-primary-color-filled)"

export interface LogoProps {
    size: number
    themed?: boolean
}

export function Logo(props: Readonly<LogoProps>) {
    const { primaryColor } = useMantineTheme()
    const fill = props.themed && primaryColor !== Constants.theme.defaultPrimaryColor ? primaryFill : logoOrange

    return (
        <svg
            role="img"
            height={props.size}
            width={props.size}
            style={{ display: "block" }}
            viewBox="0 0 6.5625 6.5625"
            xmlns="http://www.w3.org/2000/svg"
        >
            <title>CommaFeed logo</title>
            <rect fill={fill} rx="0.7" ry="0.7" height="6.5625" width="6.5625" />
            <path
                d="m1.9761,1.5289c2.9002,0,2.9002,2.9101,2.9002,2.9101"
                fill="none"
                stroke="#FFF"
                strokeLinecap="round"
                strokeWidth="0.78125"
            />
            <path
                d="m1.9688,2.875c1.5705-0.00908,1.5705,1.5639,1.5705,1.5639"
                fill="none"
                stroke="#FFF"
                strokeLinecap="round"
                strokeWidth="0.78125"
            />
            <path
                d="m2.6503,4.4062c0,0.23366-0.10712,0.47418-0.24663,0.6537-0.1814,0.2333-0.5705,0.5618-0.6913,0.5653,0.0402-0.0662,0.263-0.5654,0.2563-0.5654-0.36423,0-0.6595-0.29265-0.6595-0.65365s0.29527-0.65365,0.6595-0.65365,0.68159,0.29265,0.68159,0.65365z"
                fill="#FFF"
            />
        </svg>
    )
}
