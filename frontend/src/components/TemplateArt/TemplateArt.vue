<script setup>
defineProps({ kind: String })
</script>

<template>
  <svg
    viewBox="0 0 220 126"
    fill="none"
    stroke="#151619"
    stroke-width="2.2"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <g v-if="kind === 'blank'">
      <path d="M67 98q9 10 44 8t56-11" stroke="#d8dce4" stroke-width="5" />
      <g transform="rotate(-10 106 65)">
        <path d="M81 25h43l18 18v58a5 5 0 0 1-5 5H81a5 5 0 0 1-5-5V30q0-5 5-5Z" fill="#18191b" />
        <path d="M77 20h43l18 18v58a5 5 0 0 1-5 5H77a5 5 0 0 1-5-5V25q0-5 5-5Z" fill="white" />
        <path d="M120 20v14q0 4 4 4h14" fill="#e4e8f4" />
        <path d="M83 35h18" stroke-width="3.2" />
        <path d="M83 49h44v37H83z" fill="#fff" />
        <path d="M83 49h44v10H83z" fill="#c3ceff" />
        <path d="M83 68h44m-44 9h44M98 49v37m14-37v37" stroke-width="1.5" />
      </g>
      <circle cx="145" cy="86" r="20" fill="#17181a" />
      <circle cx="143" cy="83" r="20" fill="#5673fa" />
      <path d="M143 74v18m-9-9h18" stroke="white" stroke-width="3.5" />
      <path d="m54 41-8-4m12-3-4-9m-1 24h-8M164 46h10m-5-5v10" />
      <path d="M60 80h-9m4.5-4.5v9" stroke="#5572ff" />
    </g>
    <g v-else-if="kind === 'project' || kind === 'content'">
      <path d="M55 101q62 12 115 0" stroke="#d8dce4" stroke-width="5" />
      <g transform="rotate(-9 98 65)">
        <rect x="57" y="37" width="76" height="62" rx="5" fill="#18191c" />
        <rect x="54" y="33" width="76" height="62" rx="5" fill="#fff" />
        <path d="M54 49h76M63 63h12v12H63z" fill="#b8c6ff" />
        <path d="M62 41h2m5 0h2m5 0h2" stroke-width="3" />
      </g>
      <g transform="rotate(8 123 62)">
        <rect x="87" y="27" width="70" height="78" rx="6" fill="#17181a" />
        <rect x="83" y="23" width="70" height="78" rx="6" fill="#fff" />
        <path d="M104 20h8a6 6 0 0 1 12 0h8v11h-28Z" fill="#5774ff" />
        <path d="M95 43h10v10H95zm0 17h10v10H95zm0 17h10v10H95z" fill="#fff" stroke-width="1.7" />
        <path d="m96 46 4 4 8-10m-12 23 4 4 8-10" stroke="#496aff" stroke-width="3" />
        <path d="M114 47h26m-26 17h17m-17 17h11" />
      </g>
      <circle cx="151" cy="86" r="19" fill="#17181a" />
      <circle cx="149" cy="84" r="19" fill="#5573fa" />
      <path d="m140 84 6 6 12-13" stroke="white" stroke-width="3.5" />
      <path d="m164 44 9-6m-6 14 11-1m-17-16 4-7M44 81h-9m4.5-4.5v9" />
      <path d="M65 21h9m-4.5-4.5v9" stroke="#5572ff" />
    </g>
    <g v-else-if="kind === 'budget'">
      <path d="M52 102q38 9 113 0" stroke="#d8dce4" stroke-width="5" />
      <g transform="rotate(-13 88 59)">
        <path d="M67 21l6 5 6-5 6 5 6-5 6 5 6-5 6 5 6-5v70H67Z" fill="white" />
        <path d="M77 39h24m-24 8h16m-16 9h26m-26 8h20" />
      </g>
      <g transform="rotate(11 128 63)">
        <rect x="100" y="25" width="60" height="77" rx="7" fill="#18191c" />
        <rect x="96" y="22" width="60" height="77" rx="7" fill="white" />
        <rect x="104" y="31" width="44" height="16" rx="2" fill="#c8d2ff" />
        <path d="M129 36h2v6m5-6h6l-6 6h6" stroke-width="1.6" />
        <path d="M111 58h1m12 0h1m12 0h1m-27 13h1m12 0h1m-14 13h1m12 0h1" stroke-width="7" />
        <rect x="134" y="67" width="9" height="21" rx="3" fill="#5774ff" />
      </g>
      <circle cx="80" cy="86" r="20" fill="#18191c" />
      <circle cx="76" cy="84" r="20" fill="#ffca54" />
      <path d="m72 75 5 9 8-7m-15 5 13 3m-14 2 13 3m-5-6-2 10" stroke-width="2.5" />
      <path d="M49 54H38m5.5-5.5v11m122 9 10-4m-11 12h11m-13 7 8 5" />
      <path d="M179 36h-9m4.5-4.5v9" stroke="#5572ff" />
    </g>
    <g v-else>
      <path d="M55 102q45 10 117 0" stroke="#d8dce4" stroke-width="5" />
      <path d="M55 98h111" />
      <path d="M65 77h19v21H65zm33-16h19v37H98zm33-16h19v53h-19z" fill="#1b1b1e" />
      <path d="M61 73h19v25H61zm33-16h19v41H94z" fill="white" />
      <path d="M127 41h19v57h-19z" fill="#6380ff" />
      <path d="m62 83 8-9m-8 18 16-18M67 98l13-14m-4 14 4-5" stroke-width="1.4" />
      <path d="M50 63 84 35l19 9 39-26" stroke-width="3" />
      <path d="m123 20 21-4-6 17-4-10z" fill="#17181a" />
      <circle cx="150" cy="79" r="20" fill="#17181a" />
      <circle cx="148" cy="77" r="20" fill="white" />
      <path d="M148 57v20h20a20 20 0 0 0-20-20Z" fill="#ffca54" />
      <path d="m148 77-16 12a20 20 0 0 1 16-32Z" fill="#d0d9ff" />
      <path d="M54 32H44m5-5v10m112 11 8-6m-2 14 10-1" />
      <path d="M95 19h-9m4.5-4.5v9" stroke="#5572ff" />
    </g>
  </svg>
</template>
