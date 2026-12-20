from deepeval.dataset import EvaluationDataset, Golden
from deepeval.test_case import ToolCall

dataset = EvaluationDataset(
    goldens=[
        # ── 直接查询 ──
        Golden(
            input="What room types are currently available?",
            expected_output="There are 6 available room types: Garden 66 Suite (300.00), E500 (500.00), Kapok 66 Suite (450.00), Premier Room (200.00, up to 1), Garden Executive Suite (600.00, up to 4), and Ling Nan Suite (100.00).",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="How much does the Kapok 66 Suite cost and how many people can it hold?",
            expected_output="The Kapok 66 Suite costs 450.00 and accommodates up to 3 guests.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),

        # ── 极值筛选（含陷阱：最便宜的不是最小/最基础的房型）──
        Golden(
            input="Which is the cheapest room and what is its price?",
            expected_output="The cheapest room is the Ling Nan Suite at 100.00.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="What is the most expensive room option available?",
            expected_output="The most expensive room is the Garden Executive Suite at 600.00.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="Which room has the largest floor area?",
            expected_output="The Ling Nan Suite is the largest at 192 sqm.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),

        # ── 容量约束 ──
        Golden(
            input="I'm traveling with a group of 4. Which rooms can accommodate us?",
            expected_output="Only the Garden Executive Suite can hold 4 guests (max occupancy 4).",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="List all rooms that can fit at least 3 people.",
            expected_output="Rooms that can fit at least 3 people: E500 (up to 3), Kapok 66 Suite (up to 3), and Garden Executive Suite (up to 4).",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),

        # ── 设施筛选 ──
        Golden(
            input="Do you have a room with a private butler service?",
            expected_output="Yes, the Kapok 66 Suite offers exclusive private butler service.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="Which room includes a treadmill or gym facility?",
            expected_output="The Garden Executive Suite is equipped with a treadmill and gym facility.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="Which rooms have a separate living room?",
            expected_output="Three rooms have a separate living room: Kapok 66 Suite, Garden Executive Suite, and Ling Nan Suite.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="Are there rooms with a coffee machine?",
            expected_output="Yes. The E500, Premier Room, and Ling Nan Suite have a coffee machine.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="Do all the available rooms provide Wi-Fi?",
            expected_output="Yes, all 6 available room types include Wi-Fi.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),

        # ── 价格区间 / 对比 ──
        Golden(
            input="Which rooms are priced under 300?",
            expected_output="Two rooms are under 300: the Ling Nan Suite (100.00) and the Premier Room (200.00).",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="Between the E500 and the Premier Room, which one is cheaper?",
            expected_output="The Premier Room (200.00) is cheaper than the E500 (500.00).",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
        Golden(
            input="What is the price difference between the Garden 66 Suite and the Garden Executive Suite?",
            expected_output="The price difference is 300.00 (Garden Executive Suite 600.00 minus Garden 66 Suite 300.00).",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
    ]

)