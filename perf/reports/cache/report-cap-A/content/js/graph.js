/*
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
*/
$(document).ready(function() {

    $(".click-title").mouseenter( function(    e){
        e.preventDefault();
        this.style.cursor="pointer";
    });
    $(".click-title").mousedown( function(event){
        event.preventDefault();
    });

    // Ugly code while this script is shared among several pages
    try{
        refreshHitsPerSecond(true);
    } catch(e){}
    try{
        refreshResponseTimeOverTime(true);
    } catch(e){}
    try{
        refreshResponseTimePercentiles();
    } catch(e){}
});


var responseTimePercentilesInfos = {
        data: {"result": {"minY": 9.0, "minX": 0.0, "maxY": 1983.0, "series": [{"data": [[0.0, 9.0], [0.1, 15.0], [0.2, 20.0], [0.3, 25.0], [0.4, 29.0], [0.5, 35.0], [0.6, 40.0], [0.7, 44.0], [0.8, 49.0], [0.9, 59.0], [1.0, 66.0], [1.1, 72.0], [1.2, 77.0], [1.3, 82.0], [1.4, 87.0], [1.5, 91.0], [1.6, 95.0], [1.7, 98.0], [1.8, 102.0], [1.9, 108.0], [2.0, 113.0], [2.1, 117.0], [2.2, 123.0], [2.3, 129.0], [2.4, 135.0], [2.5, 138.0], [2.6, 146.0], [2.7, 150.0], [2.8, 154.0], [2.9, 158.0], [3.0, 162.0], [3.1, 165.0], [3.2, 169.0], [3.3, 171.0], [3.4, 174.0], [3.5, 177.0], [3.6, 179.0], [3.7, 182.0], [3.8, 186.0], [3.9, 189.0], [4.0, 193.0], [4.1, 197.0], [4.2, 203.0], [4.3, 208.0], [4.4, 212.0], [4.5, 216.0], [4.6, 218.0], [4.7, 225.0], [4.8, 229.0], [4.9, 233.0], [5.0, 235.0], [5.1, 239.0], [5.2, 243.0], [5.3, 246.0], [5.4, 249.0], [5.5, 252.0], [5.6, 255.0], [5.7, 257.0], [5.8, 260.0], [5.9, 263.0], [6.0, 265.0], [6.1, 268.0], [6.2, 270.0], [6.3, 273.0], [6.4, 276.0], [6.5, 279.0], [6.6, 281.0], [6.7, 284.0], [6.8, 286.0], [6.9, 289.0], [7.0, 291.0], [7.1, 294.0], [7.2, 297.0], [7.3, 300.0], [7.4, 303.0], [7.5, 306.0], [7.6, 309.0], [7.7, 312.0], [7.8, 314.0], [7.9, 317.0], [8.0, 320.0], [8.1, 322.0], [8.2, 326.0], [8.3, 328.0], [8.4, 331.0], [8.5, 332.0], [8.6, 334.0], [8.7, 336.0], [8.8, 339.0], [8.9, 341.0], [9.0, 342.0], [9.1, 345.0], [9.2, 347.0], [9.3, 349.0], [9.4, 352.0], [9.5, 354.0], [9.6, 358.0], [9.7, 359.0], [9.8, 361.0], [9.9, 364.0], [10.0, 366.0], [10.1, 368.0], [10.2, 371.0], [10.3, 373.0], [10.4, 375.0], [10.5, 378.0], [10.6, 380.0], [10.7, 382.0], [10.8, 384.0], [10.9, 387.0], [11.0, 388.0], [11.1, 391.0], [11.2, 393.0], [11.3, 396.0], [11.4, 398.0], [11.5, 400.0], [11.6, 402.0], [11.7, 404.0], [11.8, 406.0], [11.9, 408.0], [12.0, 410.0], [12.1, 411.0], [12.2, 412.0], [12.3, 415.0], [12.4, 417.0], [12.5, 419.0], [12.6, 421.0], [12.7, 424.0], [12.8, 427.0], [12.9, 429.0], [13.0, 430.0], [13.1, 432.0], [13.2, 434.0], [13.3, 436.0], [13.4, 438.0], [13.5, 440.0], [13.6, 442.0], [13.7, 444.0], [13.8, 447.0], [13.9, 449.0], [14.0, 451.0], [14.1, 454.0], [14.2, 455.0], [14.3, 457.0], [14.4, 460.0], [14.5, 462.0], [14.6, 465.0], [14.7, 467.0], [14.8, 470.0], [14.9, 472.0], [15.0, 474.0], [15.1, 476.0], [15.2, 478.0], [15.3, 480.0], [15.4, 482.0], [15.5, 483.0], [15.6, 485.0], [15.7, 487.0], [15.8, 489.0], [15.9, 490.0], [16.0, 492.0], [16.1, 493.0], [16.2, 495.0], [16.3, 497.0], [16.4, 499.0], [16.5, 502.0], [16.6, 504.0], [16.7, 505.0], [16.8, 507.0], [16.9, 510.0], [17.0, 513.0], [17.1, 515.0], [17.2, 518.0], [17.3, 521.0], [17.4, 524.0], [17.5, 527.0], [17.6, 529.0], [17.7, 531.0], [17.8, 533.0], [17.9, 535.0], [18.0, 537.0], [18.1, 540.0], [18.2, 541.0], [18.3, 543.0], [18.4, 545.0], [18.5, 547.0], [18.6, 550.0], [18.7, 552.0], [18.8, 554.0], [18.9, 557.0], [19.0, 558.0], [19.1, 562.0], [19.2, 564.0], [19.3, 565.0], [19.4, 568.0], [19.5, 570.0], [19.6, 571.0], [19.7, 573.0], [19.8, 575.0], [19.9, 577.0], [20.0, 580.0], [20.1, 582.0], [20.2, 583.0], [20.3, 585.0], [20.4, 588.0], [20.5, 590.0], [20.6, 592.0], [20.7, 594.0], [20.8, 596.0], [20.9, 598.0], [21.0, 599.0], [21.1, 602.0], [21.2, 604.0], [21.3, 606.0], [21.4, 608.0], [21.5, 610.0], [21.6, 612.0], [21.7, 614.0], [21.8, 616.0], [21.9, 617.0], [22.0, 619.0], [22.1, 621.0], [22.2, 622.0], [22.3, 624.0], [22.4, 626.0], [22.5, 627.0], [22.6, 629.0], [22.7, 630.0], [22.8, 632.0], [22.9, 633.0], [23.0, 634.0], [23.1, 636.0], [23.2, 637.0], [23.3, 638.0], [23.4, 639.0], [23.5, 641.0], [23.6, 642.0], [23.7, 643.0], [23.8, 644.0], [23.9, 646.0], [24.0, 647.0], [24.1, 648.0], [24.2, 649.0], [24.3, 651.0], [24.4, 652.0], [24.5, 653.0], [24.6, 654.0], [24.7, 655.0], [24.8, 657.0], [24.9, 657.0], [25.0, 658.0], [25.1, 659.0], [25.2, 660.0], [25.3, 661.0], [25.4, 662.0], [25.5, 664.0], [25.6, 664.0], [25.7, 665.0], [25.8, 666.0], [25.9, 668.0], [26.0, 669.0], [26.1, 670.0], [26.2, 671.0], [26.3, 672.0], [26.4, 673.0], [26.5, 674.0], [26.6, 675.0], [26.7, 676.0], [26.8, 677.0], [26.9, 677.0], [27.0, 678.0], [27.1, 679.0], [27.2, 680.0], [27.3, 682.0], [27.4, 683.0], [27.5, 684.0], [27.6, 685.0], [27.7, 686.0], [27.8, 686.0], [27.9, 688.0], [28.0, 689.0], [28.1, 690.0], [28.2, 691.0], [28.3, 692.0], [28.4, 693.0], [28.5, 694.0], [28.6, 695.0], [28.7, 695.0], [28.8, 696.0], [28.9, 697.0], [29.0, 698.0], [29.1, 699.0], [29.2, 700.0], [29.3, 701.0], [29.4, 702.0], [29.5, 703.0], [29.6, 703.0], [29.7, 704.0], [29.8, 704.0], [29.9, 705.0], [30.0, 706.0], [30.1, 707.0], [30.2, 708.0], [30.3, 709.0], [30.4, 710.0], [30.5, 711.0], [30.6, 712.0], [30.7, 713.0], [30.8, 714.0], [30.9, 715.0], [31.0, 715.0], [31.1, 716.0], [31.2, 716.0], [31.3, 717.0], [31.4, 718.0], [31.5, 719.0], [31.6, 720.0], [31.7, 720.0], [31.8, 721.0], [31.9, 722.0], [32.0, 723.0], [32.1, 723.0], [32.2, 724.0], [32.3, 724.0], [32.4, 725.0], [32.5, 726.0], [32.6, 727.0], [32.7, 727.0], [32.8, 728.0], [32.9, 729.0], [33.0, 730.0], [33.1, 731.0], [33.2, 732.0], [33.3, 733.0], [33.4, 733.0], [33.5, 734.0], [33.6, 735.0], [33.7, 736.0], [33.8, 736.0], [33.9, 737.0], [34.0, 738.0], [34.1, 738.0], [34.2, 739.0], [34.3, 739.0], [34.4, 740.0], [34.5, 741.0], [34.6, 741.0], [34.7, 742.0], [34.8, 743.0], [34.9, 743.0], [35.0, 744.0], [35.1, 744.0], [35.2, 745.0], [35.3, 746.0], [35.4, 747.0], [35.5, 747.0], [35.6, 748.0], [35.7, 749.0], [35.8, 749.0], [35.9, 750.0], [36.0, 750.0], [36.1, 751.0], [36.2, 752.0], [36.3, 752.0], [36.4, 753.0], [36.5, 754.0], [36.6, 754.0], [36.7, 755.0], [36.8, 755.0], [36.9, 756.0], [37.0, 757.0], [37.1, 757.0], [37.2, 758.0], [37.3, 759.0], [37.4, 759.0], [37.5, 760.0], [37.6, 760.0], [37.7, 761.0], [37.8, 762.0], [37.9, 763.0], [38.0, 764.0], [38.1, 764.0], [38.2, 765.0], [38.3, 765.0], [38.4, 766.0], [38.5, 767.0], [38.6, 767.0], [38.7, 768.0], [38.8, 769.0], [38.9, 770.0], [39.0, 771.0], [39.1, 771.0], [39.2, 772.0], [39.3, 773.0], [39.4, 774.0], [39.5, 774.0], [39.6, 775.0], [39.7, 776.0], [39.8, 777.0], [39.9, 777.0], [40.0, 778.0], [40.1, 778.0], [40.2, 779.0], [40.3, 780.0], [40.4, 781.0], [40.5, 781.0], [40.6, 782.0], [40.7, 782.0], [40.8, 783.0], [40.9, 784.0], [41.0, 784.0], [41.1, 785.0], [41.2, 785.0], [41.3, 786.0], [41.4, 786.0], [41.5, 787.0], [41.6, 787.0], [41.7, 788.0], [41.8, 788.0], [41.9, 789.0], [42.0, 790.0], [42.1, 790.0], [42.2, 791.0], [42.3, 791.0], [42.4, 792.0], [42.5, 793.0], [42.6, 793.0], [42.7, 794.0], [42.8, 794.0], [42.9, 795.0], [43.0, 796.0], [43.1, 796.0], [43.2, 797.0], [43.3, 797.0], [43.4, 798.0], [43.5, 798.0], [43.6, 799.0], [43.7, 800.0], [43.8, 801.0], [43.9, 801.0], [44.0, 802.0], [44.1, 803.0], [44.2, 803.0], [44.3, 804.0], [44.4, 804.0], [44.5, 805.0], [44.6, 806.0], [44.7, 806.0], [44.8, 807.0], [44.9, 808.0], [45.0, 808.0], [45.1, 809.0], [45.2, 810.0], [45.3, 810.0], [45.4, 811.0], [45.5, 812.0], [45.6, 812.0], [45.7, 813.0], [45.8, 814.0], [45.9, 814.0], [46.0, 815.0], [46.1, 815.0], [46.2, 816.0], [46.3, 817.0], [46.4, 817.0], [46.5, 818.0], [46.6, 818.0], [46.7, 819.0], [46.8, 819.0], [46.9, 820.0], [47.0, 821.0], [47.1, 822.0], [47.2, 822.0], [47.3, 823.0], [47.4, 823.0], [47.5, 824.0], [47.6, 824.0], [47.7, 825.0], [47.8, 826.0], [47.9, 826.0], [48.0, 827.0], [48.1, 828.0], [48.2, 828.0], [48.3, 829.0], [48.4, 829.0], [48.5, 830.0], [48.6, 831.0], [48.7, 831.0], [48.8, 832.0], [48.9, 832.0], [49.0, 833.0], [49.1, 834.0], [49.2, 834.0], [49.3, 835.0], [49.4, 835.0], [49.5, 836.0], [49.6, 837.0], [49.7, 838.0], [49.8, 838.0], [49.9, 839.0], [50.0, 840.0], [50.1, 840.0], [50.2, 841.0], [50.3, 842.0], [50.4, 842.0], [50.5, 843.0], [50.6, 843.0], [50.7, 844.0], [50.8, 845.0], [50.9, 845.0], [51.0, 846.0], [51.1, 846.0], [51.2, 847.0], [51.3, 848.0], [51.4, 848.0], [51.5, 849.0], [51.6, 849.0], [51.7, 850.0], [51.8, 851.0], [51.9, 851.0], [52.0, 852.0], [52.1, 853.0], [52.2, 853.0], [52.3, 854.0], [52.4, 855.0], [52.5, 855.0], [52.6, 856.0], [52.7, 856.0], [52.8, 857.0], [52.9, 857.0], [53.0, 858.0], [53.1, 859.0], [53.2, 859.0], [53.3, 860.0], [53.4, 860.0], [53.5, 861.0], [53.6, 861.0], [53.7, 862.0], [53.8, 863.0], [53.9, 863.0], [54.0, 864.0], [54.1, 865.0], [54.2, 865.0], [54.3, 866.0], [54.4, 867.0], [54.5, 867.0], [54.6, 868.0], [54.7, 868.0], [54.8, 869.0], [54.9, 870.0], [55.0, 870.0], [55.1, 871.0], [55.2, 871.0], [55.3, 872.0], [55.4, 873.0], [55.5, 873.0], [55.6, 874.0], [55.7, 874.0], [55.8, 875.0], [55.9, 875.0], [56.0, 876.0], [56.1, 876.0], [56.2, 877.0], [56.3, 877.0], [56.4, 878.0], [56.5, 878.0], [56.6, 879.0], [56.7, 879.0], [56.8, 880.0], [56.9, 880.0], [57.0, 881.0], [57.1, 881.0], [57.2, 882.0], [57.3, 882.0], [57.4, 883.0], [57.5, 883.0], [57.6, 884.0], [57.7, 884.0], [57.8, 885.0], [57.9, 885.0], [58.0, 886.0], [58.1, 887.0], [58.2, 887.0], [58.3, 888.0], [58.4, 888.0], [58.5, 889.0], [58.6, 889.0], [58.7, 890.0], [58.8, 890.0], [58.9, 891.0], [59.0, 891.0], [59.1, 892.0], [59.2, 892.0], [59.3, 893.0], [59.4, 893.0], [59.5, 894.0], [59.6, 894.0], [59.7, 895.0], [59.8, 895.0], [59.9, 896.0], [60.0, 897.0], [60.1, 897.0], [60.2, 898.0], [60.3, 898.0], [60.4, 899.0], [60.5, 899.0], [60.6, 900.0], [60.7, 900.0], [60.8, 900.0], [60.9, 901.0], [61.0, 901.0], [61.1, 902.0], [61.2, 902.0], [61.3, 903.0], [61.4, 903.0], [61.5, 904.0], [61.6, 904.0], [61.7, 905.0], [61.8, 905.0], [61.9, 905.0], [62.0, 906.0], [62.1, 906.0], [62.2, 907.0], [62.3, 907.0], [62.4, 908.0], [62.5, 908.0], [62.6, 909.0], [62.7, 909.0], [62.8, 910.0], [62.9, 910.0], [63.0, 910.0], [63.1, 911.0], [63.2, 911.0], [63.3, 912.0], [63.4, 912.0], [63.5, 913.0], [63.6, 914.0], [63.7, 914.0], [63.8, 915.0], [63.9, 915.0], [64.0, 916.0], [64.1, 916.0], [64.2, 916.0], [64.3, 917.0], [64.4, 917.0], [64.5, 918.0], [64.6, 918.0], [64.7, 919.0], [64.8, 920.0], [64.9, 920.0], [65.0, 921.0], [65.1, 921.0], [65.2, 922.0], [65.3, 922.0], [65.4, 923.0], [65.5, 924.0], [65.6, 924.0], [65.7, 925.0], [65.8, 925.0], [65.9, 926.0], [66.0, 927.0], [66.1, 927.0], [66.2, 927.0], [66.3, 928.0], [66.4, 929.0], [66.5, 929.0], [66.6, 930.0], [66.7, 930.0], [66.8, 931.0], [66.9, 932.0], [67.0, 932.0], [67.1, 933.0], [67.2, 933.0], [67.3, 934.0], [67.4, 935.0], [67.5, 935.0], [67.6, 936.0], [67.7, 937.0], [67.8, 937.0], [67.9, 938.0], [68.0, 938.0], [68.1, 939.0], [68.2, 939.0], [68.3, 940.0], [68.4, 940.0], [68.5, 941.0], [68.6, 941.0], [68.7, 942.0], [68.8, 943.0], [68.9, 943.0], [69.0, 944.0], [69.1, 944.0], [69.2, 945.0], [69.3, 946.0], [69.4, 947.0], [69.5, 947.0], [69.6, 948.0], [69.7, 948.0], [69.8, 949.0], [69.9, 949.0], [70.0, 950.0], [70.1, 951.0], [70.2, 951.0], [70.3, 951.0], [70.4, 952.0], [70.5, 953.0], [70.6, 953.0], [70.7, 954.0], [70.8, 954.0], [70.9, 955.0], [71.0, 956.0], [71.1, 956.0], [71.2, 957.0], [71.3, 958.0], [71.4, 958.0], [71.5, 959.0], [71.6, 959.0], [71.7, 960.0], [71.8, 961.0], [71.9, 961.0], [72.0, 962.0], [72.1, 962.0], [72.2, 963.0], [72.3, 964.0], [72.4, 964.0], [72.5, 965.0], [72.6, 965.0], [72.7, 966.0], [72.8, 967.0], [72.9, 967.0], [73.0, 968.0], [73.1, 968.0], [73.2, 969.0], [73.3, 969.0], [73.4, 970.0], [73.5, 971.0], [73.6, 971.0], [73.7, 972.0], [73.8, 973.0], [73.9, 973.0], [74.0, 974.0], [74.1, 975.0], [74.2, 975.0], [74.3, 976.0], [74.4, 977.0], [74.5, 977.0], [74.6, 978.0], [74.7, 979.0], [74.8, 979.0], [74.9, 980.0], [75.0, 980.0], [75.1, 981.0], [75.2, 981.0], [75.3, 982.0], [75.4, 983.0], [75.5, 983.0], [75.6, 984.0], [75.7, 985.0], [75.8, 985.0], [75.9, 986.0], [76.0, 987.0], [76.1, 987.0], [76.2, 988.0], [76.3, 988.0], [76.4, 989.0], [76.5, 990.0], [76.6, 990.0], [76.7, 991.0], [76.8, 991.0], [76.9, 992.0], [77.0, 993.0], [77.1, 993.0], [77.2, 994.0], [77.3, 995.0], [77.4, 995.0], [77.5, 996.0], [77.6, 997.0], [77.7, 997.0], [77.8, 998.0], [77.9, 999.0], [78.0, 999.0], [78.1, 1000.0], [78.2, 1001.0], [78.3, 1001.0], [78.4, 1002.0], [78.5, 1003.0], [78.6, 1003.0], [78.7, 1004.0], [78.8, 1005.0], [78.9, 1006.0], [79.0, 1006.0], [79.1, 1007.0], [79.2, 1008.0], [79.3, 1009.0], [79.4, 1010.0], [79.5, 1010.0], [79.6, 1011.0], [79.7, 1012.0], [79.8, 1012.0], [79.9, 1013.0], [80.0, 1014.0], [80.1, 1015.0], [80.2, 1015.0], [80.3, 1016.0], [80.4, 1017.0], [80.5, 1018.0], [80.6, 1018.0], [80.7, 1019.0], [80.8, 1020.0], [80.9, 1021.0], [81.0, 1022.0], [81.1, 1023.0], [81.2, 1023.0], [81.3, 1024.0], [81.4, 1025.0], [81.5, 1026.0], [81.6, 1027.0], [81.7, 1028.0], [81.8, 1029.0], [81.9, 1030.0], [82.0, 1030.0], [82.1, 1031.0], [82.2, 1031.0], [82.3, 1032.0], [82.4, 1033.0], [82.5, 1033.0], [82.6, 1034.0], [82.7, 1035.0], [82.8, 1036.0], [82.9, 1037.0], [83.0, 1038.0], [83.1, 1039.0], [83.2, 1040.0], [83.3, 1040.0], [83.4, 1041.0], [83.5, 1042.0], [83.6, 1043.0], [83.7, 1043.0], [83.8, 1044.0], [83.9, 1045.0], [84.0, 1047.0], [84.1, 1047.0], [84.2, 1048.0], [84.3, 1049.0], [84.4, 1051.0], [84.5, 1052.0], [84.6, 1053.0], [84.7, 1054.0], [84.8, 1055.0], [84.9, 1056.0], [85.0, 1056.0], [85.1, 1057.0], [85.2, 1058.0], [85.3, 1059.0], [85.4, 1060.0], [85.5, 1061.0], [85.6, 1062.0], [85.7, 1063.0], [85.8, 1065.0], [85.9, 1066.0], [86.0, 1067.0], [86.1, 1068.0], [86.2, 1068.0], [86.3, 1069.0], [86.4, 1070.0], [86.5, 1071.0], [86.6, 1072.0], [86.7, 1073.0], [86.8, 1074.0], [86.9, 1075.0], [87.0, 1075.0], [87.1, 1076.0], [87.2, 1077.0], [87.3, 1078.0], [87.4, 1079.0], [87.5, 1080.0], [87.6, 1081.0], [87.7, 1082.0], [87.8, 1083.0], [87.9, 1084.0], [88.0, 1085.0], [88.1, 1086.0], [88.2, 1087.0], [88.3, 1088.0], [88.4, 1089.0], [88.5, 1090.0], [88.6, 1091.0], [88.7, 1092.0], [88.8, 1093.0], [88.9, 1094.0], [89.0, 1095.0], [89.1, 1096.0], [89.2, 1097.0], [89.3, 1099.0], [89.4, 1100.0], [89.5, 1101.0], [89.6, 1102.0], [89.7, 1103.0], [89.8, 1104.0], [89.9, 1106.0], [90.0, 1107.0], [90.1, 1108.0], [90.2, 1110.0], [90.3, 1111.0], [90.4, 1112.0], [90.5, 1113.0], [90.6, 1114.0], [90.7, 1115.0], [90.8, 1116.0], [90.9, 1117.0], [91.0, 1118.0], [91.1, 1120.0], [91.2, 1121.0], [91.3, 1123.0], [91.4, 1124.0], [91.5, 1125.0], [91.6, 1126.0], [91.7, 1127.0], [91.8, 1129.0], [91.9, 1131.0], [92.0, 1132.0], [92.1, 1133.0], [92.2, 1135.0], [92.3, 1137.0], [92.4, 1139.0], [92.5, 1140.0], [92.6, 1142.0], [92.7, 1143.0], [92.8, 1145.0], [92.9, 1146.0], [93.0, 1148.0], [93.1, 1149.0], [93.2, 1151.0], [93.3, 1153.0], [93.4, 1155.0], [93.5, 1156.0], [93.6, 1158.0], [93.7, 1160.0], [93.8, 1162.0], [93.9, 1164.0], [94.0, 1166.0], [94.1, 1168.0], [94.2, 1169.0], [94.3, 1171.0], [94.4, 1173.0], [94.5, 1175.0], [94.6, 1177.0], [94.7, 1178.0], [94.8, 1181.0], [94.9, 1183.0], [95.0, 1185.0], [95.1, 1188.0], [95.2, 1190.0], [95.3, 1192.0], [95.4, 1196.0], [95.5, 1198.0], [95.6, 1200.0], [95.7, 1204.0], [95.8, 1207.0], [95.9, 1210.0], [96.0, 1212.0], [96.1, 1214.0], [96.2, 1218.0], [96.3, 1220.0], [96.4, 1223.0], [96.5, 1225.0], [96.6, 1227.0], [96.7, 1230.0], [96.8, 1233.0], [96.9, 1237.0], [97.0, 1241.0], [97.1, 1245.0], [97.2, 1253.0], [97.3, 1259.0], [97.4, 1263.0], [97.5, 1268.0], [97.6, 1272.0], [97.7, 1277.0], [97.8, 1281.0], [97.9, 1285.0], [98.0, 1291.0], [98.1, 1295.0], [98.2, 1301.0], [98.3, 1307.0], [98.4, 1316.0], [98.5, 1325.0], [98.6, 1337.0], [98.7, 1346.0], [98.8, 1353.0], [98.9, 1362.0], [99.0, 1374.0], [99.1, 1384.0], [99.2, 1394.0], [99.3, 1407.0], [99.4, 1426.0], [99.5, 1443.0], [99.6, 1468.0], [99.7, 1488.0], [99.8, 1523.0], [99.9, 1590.0], [100.0, 1983.0]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "maxX": 100.0, "title": "Response Time Percentiles"}},
        getOptions: function() {
            return {
                series: {
                    points: { show: false }
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimePercentiles'
                },
                xaxis: {
                    tickDecimals: 1,
                    axisLabel: "Percentiles",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Percentile value in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : %x.2 percentile was %y ms"
                },
                selection: { mode: "xy" },
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesResponseTimePercentiles"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimesPercentiles"), dataset, options);
            // setup overview
            $.plot($("#overviewResponseTimesPercentiles"), dataset, prepareOverviewOptions(options));
        }
};

/**
 * @param elementId Id of element where we display message
 */
function setEmptyGraph(elementId) {
    $(function() {
        $(elementId).text("No graph series with filter="+seriesFilter);
    });
}

// Response times percentiles
function refreshResponseTimePercentiles() {
    var infos = responseTimePercentilesInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyResponseTimePercentiles");
        return;
    }
    if (isGraph($("#flotResponseTimesPercentiles"))){
        infos.createGraph();
    } else {
        var choiceContainer = $("#choicesResponseTimePercentiles");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimesPercentiles", "#overviewResponseTimesPercentiles");
        $('#bodyResponseTimePercentiles .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
}

var responseTimeDistributionInfos = {
        data: {"result": {"minY": 1.0, "minX": 0.0, "maxY": 4839.0, "series": [{"data": [[0.0, 482.0], [600.0, 2269.0], [700.0, 4015.0], [200.0, 872.0], [800.0, 4697.0], [900.0, 4839.0], [1000.0, 3143.0], [1100.0, 1721.0], [300.0, 1168.0], [1200.0, 721.0], [1300.0, 301.0], [1400.0, 133.0], [1500.0, 47.0], [100.0, 664.0], [400.0, 1367.0], [1600.0, 20.0], [1700.0, 6.0], [1900.0, 1.0], [500.0, 1272.0]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 100, "maxX": 1900.0, "title": "Response Time Distribution"}},
        getOptions: function() {
            var granularity = this.data.result.granularity;
            return {
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimeDistribution'
                },
                xaxis:{
                    axisLabel: "Response times in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of responses",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                bars : {
                    show: true,
                    barWidth: this.data.result.granularity
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: function(label, xval, yval, flotItem){
                        return yval + " responses for " + label + " were between " + xval + " and " + (xval + granularity) + " ms";
                    }
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimeDistribution"), prepareData(data.result.series, $("#choicesResponseTimeDistribution")), options);
        }

};

// Response time distribution
function refreshResponseTimeDistribution() {
    var infos = responseTimeDistributionInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyResponseTimeDistribution");
        return;
    }
    if (isGraph($("#flotResponseTimeDistribution"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesResponseTimeDistribution");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        $('#footerResponseTimeDistribution .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};


var syntheticResponseTimeDistributionInfos = {
        data: {"result": {"minY": 73.0, "minX": 0.0, "ticks": [[0, "Requests having \nresponse time <= 500ms"], [1, "Requests having \nresponse time > 500ms and <= 1,500ms"], [2, "Requests having \nresponse time > 1,500ms"], [3, "Requests in error"]], "maxY": 23103.0, "series": [{"data": [[0.0, 4562.0]], "color": "#9ACD32", "isOverall": false, "label": "Requests having \nresponse time <= 500ms", "isController": false}, {"data": [[1.0, 23103.0]], "color": "yellow", "isOverall": false, "label": "Requests having \nresponse time > 500ms and <= 1,500ms", "isController": false}, {"data": [[2.0, 73.0]], "color": "orange", "isOverall": false, "label": "Requests having \nresponse time > 1,500ms", "isController": false}, {"data": [], "color": "#FF6347", "isOverall": false, "label": "Requests in error", "isController": false}], "supportsControllersDiscrimination": false, "maxX": 2.0, "title": "Synthetic Response Times Distribution"}},
        getOptions: function() {
            return {
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendSyntheticResponseTimeDistribution'
                },
                xaxis:{
                    axisLabel: "Response times ranges",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                    tickLength:0,
                    min:-0.5,
                    max:3.5
                },
                yaxis: {
                    axisLabel: "Number of responses",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                bars : {
                    show: true,
                    align: "center",
                    barWidth: 0.25,
                    fill:.75
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: function(label, xval, yval, flotItem){
                        return yval + " " + label;
                    }
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var options = this.getOptions();
            prepareOptions(options, data);
            options.xaxis.ticks = data.result.ticks;
            $.plot($("#flotSyntheticResponseTimeDistribution"), prepareData(data.result.series, $("#choicesSyntheticResponseTimeDistribution")), options);
        }

};

// Response time distribution
function refreshSyntheticResponseTimeDistribution() {
    var infos = syntheticResponseTimeDistributionInfos;
    prepareSeries(infos.data, true);
    if (isGraph($("#flotSyntheticResponseTimeDistribution"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesSyntheticResponseTimeDistribution");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        $('#footerSyntheticResponseTimeDistribution .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var activeThreadsOverTimeInfos = {
        data: {"result": {"minY": 152.3091210221227, "minX": 1.79648694E12, "maxY": 200.0, "series": [{"data": [[1.79648694E12, 152.3091210221227], [1.79648706E12, 196.21652534016948], [1.796487E12, 200.0]], "isOverall": false, "label": "note-detail 线程组", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79648706E12, "title": "Active Threads Over Time"}},
        getOptions: function() {
            return {
                series: {
                    stack: true,
                    lines: {
                        show: true,
                        fill: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of active threads",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 6,
                    show: true,
                    container: '#legendActiveThreadsOverTime'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                selection: {
                    mode: 'xy'
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : At %x there were %y active threads"
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesActiveThreadsOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotActiveThreadsOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewActiveThreadsOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Active Threads Over Time
function refreshActiveThreadsOverTime(fixTimestamps) {
    var infos = activeThreadsOverTimeInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotActiveThreadsOverTime"))) {
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesActiveThreadsOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotActiveThreadsOverTime", "#overviewActiveThreadsOverTime");
        $('#footerActiveThreadsOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var timeVsThreadsInfos = {
        data: {"result": {"minY": 24.593749999999996, "minX": 5.0, "maxY": 1385.3076923076926, "series": [{"data": [[5.0, 97.6], [6.0, 43.24999999999999], [7.0, 128.41304347826085], [8.0, 25.15151515151516], [9.0, 24.593749999999996], [10.0, 31.769230769230774], [11.0, 40.25925925925926], [12.0, 61.769230769230774], [13.0, 73.66666666666667], [14.0, 63.166666666666664], [15.0, 104.18749999999997], [16.0, 87.4], [17.0, 140.8], [18.0, 100.6551724137931], [19.0, 69.2], [20.0, 81.04166666666666], [21.0, 108.20833333333331], [22.0, 191.0909090909091], [23.0, 186.25], [24.0, 97.0], [25.0, 110.54838709677419], [26.0, 748.5], [27.0, 202.39285714285717], [28.0, 116.06896551724137], [29.0, 112.66666666666667], [30.0, 150.2592592592593], [31.0, 116.85714285714283], [32.0, 287.94117647058823], [33.0, 168.53125], [34.0, 175.45454545454544], [35.0, 139.21875], [36.0, 137.61538461538458], [37.0, 230.3], [38.0, 182.35483870967738], [39.0, 191.2702702702703], [41.0, 177.91304347826085], [43.0, 186.57894736842104], [44.0, 163.29268292682923], [46.0, 178.125], [47.0, 253.42857142857142], [48.0, 280.11764705882354], [49.0, 239.24000000000004], [50.0, 217.26315789473682], [51.0, 212.13513513513513], [52.0, 223.46153846153848], [53.0, 200.81249999999997], [54.0, 374.51162790697674], [55.0, 190.5], [56.0, 388.38888888888897], [57.0, 272.3454545454546], [59.0, 208.51428571428573], [58.0, 862.0], [60.0, 246.72727272727272], [61.0, 280.8148148148148], [62.0, 315.4347826086956], [63.0, 311.54545454545456], [64.0, 281.0], [65.0, 267.8636363636364], [66.0, 374.63157894736844], [67.0, 321.31818181818176], [68.0, 384.0], [69.0, 428.8], [70.0, 333.7142857142857], [71.0, 420.59999999999997], [72.0, 305.875], [73.0, 363.19999999999993], [74.0, 275.4583333333334], [75.0, 268.75], [76.0, 302.5], [77.0, 408.34782608695656], [78.0, 400.57142857142856], [79.0, 493.0], [82.0, 547.9777777777778], [83.0, 555.1999999999999], [84.0, 594.8333333333335], [85.0, 481.14285714285705], [86.0, 381.10204081632645], [88.0, 413.2], [89.0, 508.19999999999993], [90.0, 458.9285714285714], [91.0, 471.44444444444446], [92.0, 424.1052631578947], [93.0, 363.3333333333333], [94.0, 439.2272727272728], [95.0, 355.5517241379311], [96.0, 447.44444444444446], [97.0, 530.3333333333334], [98.0, 519.2580645161291], [99.0, 438.44444444444446], [100.0, 523.0000000000001], [101.0, 501.6666666666668], [102.0, 421.90000000000003], [103.0, 463.77777777777777], [105.0, 412.41509433962267], [106.0, 343.0], [108.0, 581.7777777777779], [109.0, 583.9999999999999], [110.0, 647.7142857142856], [111.0, 569.3181818181818], [112.0, 474.2], [113.0, 577.4], [114.0, 505.0961538461539], [115.0, 662.0], [116.0, 505.8809523809524], [117.0, 535.6666666666666], [118.0, 607.0], [119.0, 776.6666666666666], [120.0, 655.1315789473683], [121.0, 624.1600000000001], [122.0, 620.0], [123.0, 670.7599999999999], [124.0, 653.75], [125.0, 561.7199999999999], [126.0, 586.5416666666665], [128.0, 813.3333333333334], [129.0, 823.0], [130.0, 789.6956521739131], [131.0, 730.4038461538462], [133.0, 741.8043478260869], [134.0, 630.5625000000001], [135.0, 664.8333333333333], [136.0, 599.4117647058823], [137.0, 654.0], [138.0, 718.8], [139.0, 712.0000000000001], [140.0, 734.1875], [141.0, 749.9473684210527], [142.0, 634.8181818181819], [143.0, 580.2], [144.0, 635.0], [145.0, 649.2352941176471], [146.0, 680.0], [147.0, 667.7777777777776], [148.0, 683.6666666666666], [149.0, 709.4999999999999], [150.0, 745.8399999999998], [151.0, 791.4736842105264], [152.0, 740.7058823529412], [153.0, 713.4782608695652], [154.0, 639.5], [155.0, 676.8709677419356], [156.0, 673.2307692307692], [157.0, 731.2857142857143], [159.0, 762.8999999999997], [158.0, 737.625], [160.0, 726.5333333333335], [161.0, 775.5999999999999], [162.0, 787.12], [163.0, 812.3333333333333], [164.0, 810.9199999999998], [165.0, 594.6666666666666], [166.0, 720.3773584905658], [167.0, 530.4], [168.0, 831.5], [169.0, 855.4444444444446], [170.0, 812.1363636363637], [171.0, 915.8499999999997], [172.0, 895.6470588235293], [173.0, 884.0], [174.0, 745.8461538461538], [175.0, 871.4499999999999], [176.0, 916.25], [177.0, 1037.076923076923], [178.0, 862.4], [179.0, 933.4468085106384], [180.0, 891.6923076923077], [181.0, 949.4], [182.0, 870.2222222222222], [183.0, 932.8333333333333], [184.0, 892.1111111111111], [185.0, 866.2162162162163], [186.0, 789.7], [189.0, 1083.8333333333333], [190.0, 899.3829787234042], [191.0, 980.8888888888888], [187.0, 672.0], [192.0, 883.6923076923075], [193.0, 1056.6428571428569], [194.0, 1125.5263157894735], [195.0, 1249.769230769231], [196.0, 1272.4999999999998], [198.0, 1385.3076923076926], [199.0, 860.5476190476192], [197.0, 848.5], [200.0, 848.3773809018785]], "isOverall": false, "label": "POST /note/detail", "isController": false}, {"data": [[184.77478549282654, 794.4481577619148]], "isOverall": false, "label": "POST /note/detail-Aggregated", "isController": false}], "supportsControllersDiscrimination": true, "maxX": 200.0, "title": "Time VS Threads"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    axisLabel: "Number of active threads",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average response times in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: { noColumns: 2,show: true, container: '#legendTimeVsThreads' },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s: At %x.2 active threads, Average response time was %y.2 ms"
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesTimeVsThreads"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotTimesVsThreads"), dataset, options);
            // setup overview
            $.plot($("#overviewTimesVsThreads"), dataset, prepareOverviewOptions(options));
        }
};

// Time vs threads
function refreshTimeVsThreads(){
    var infos = timeVsThreadsInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyTimeVsThreads");
        return;
    }
    if(isGraph($("#flotTimesVsThreads"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesTimeVsThreads");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotTimesVsThreads", "#overviewTimesVsThreads");
        $('#footerTimeVsThreads .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var bytesThroughputOverTimeInfos = {
        data : {"result": {"minY": 18171.083333333332, "minX": 1.79648694E12, "maxY": 267721.73333333334, "series": [{"data": [[1.79648694E12, 159246.66666666666], [1.79648706E12, 95494.55], [1.796487E12, 267721.73333333334]], "isOverall": false, "label": "Bytes received per second", "isController": false}, {"data": [[1.79648694E12, 30289.916666666668], [1.79648706E12, 18171.083333333332], [1.796487E12, 50933.5]], "isOverall": false, "label": "Bytes sent per second", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79648706E12, "title": "Bytes Throughput Over Time"}},
        getOptions : function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity) ,
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Bytes / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendBytesThroughputOverTime'
                },
                selection: {
                    mode: "xy"
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y"
                }
            };
        },
        createGraph : function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesBytesThroughputOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotBytesThroughputOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewBytesThroughputOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Bytes throughput Over Time
function refreshBytesThroughputOverTime(fixTimestamps) {
    var infos = bytesThroughputOverTimeInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotBytesThroughputOverTime"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesBytesThroughputOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotBytesThroughputOverTime", "#overviewBytesThroughputOverTime");
        $('#footerBytesThroughputOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
}

var responseTimesOverTimeInfos = {
        data: {"result": {"minY": 707.4581805276229, "minX": 1.79648694E12, "maxY": 843.909103700577, "series": [{"data": [[1.79648694E12, 707.4581805276229], [1.79648706E12, 800.8154210214946], [1.796487E12, 843.909103700577]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79648706E12, "title": "Response Time Over Time"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average response time in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimesOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Average response time was %y ms"
                }
            };
        },
        createGraph: function() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesResponseTimesOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimesOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewResponseTimesOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Response Times Over Time
function refreshResponseTimeOverTime(fixTimestamps) {
    var infos = responseTimesOverTimeInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyResponseTimeOverTime");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotResponseTimesOverTime"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesResponseTimesOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimesOverTime", "#overviewResponseTimesOverTime");
        $('#footerResponseTimesOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var latenciesOverTimeInfos = {
        data: {"result": {"minY": 703.7720335975383, "minX": 1.79648694E12, "maxY": 840.6358519769223, "series": [{"data": [[1.79648694E12, 703.7720335975383], [1.79648706E12, 797.7418655097631], [1.796487E12, 840.6358519769223]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79648706E12, "title": "Latencies Over Time"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average response latencies in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendLatenciesOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Average latency was %y ms"
                }
            };
        },
        createGraph: function () {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesLatenciesOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotLatenciesOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewLatenciesOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Latencies Over Time
function refreshLatenciesOverTime(fixTimestamps) {
    var infos = latenciesOverTimeInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyLatenciesOverTime");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotLatenciesOverTime"))) {
        infos.createGraph();
    }else {
        var choiceContainer = $("#choicesLatenciesOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotLatenciesOverTime", "#overviewLatenciesOverTime");
        $('#footerLatenciesOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var connectTimeOverTimeInfos = {
        data: {"result": {"minY": 0.0262275685269177, "minX": 1.79648694E12, "maxY": 0.45309357624511887, "series": [{"data": [[1.79648694E12, 0.45309357624511887], [1.79648706E12, 0.0262275685269177], [1.796487E12, 0.333896158716758]], "isOverall": false, "label": "POST /note/detail", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79648706E12, "title": "Connect Time Over Time"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getConnectTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Average Connect Time in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendConnectTimeOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Average connect time was %y ms"
                }
            };
        },
        createGraph: function () {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesConnectTimeOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotConnectTimeOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewConnectTimeOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Connect Time Over Time
function refreshConnectTimeOverTime(fixTimestamps) {
    var infos = connectTimeOverTimeInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyConnectTimeOverTime");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotConnectTimeOverTime"))) {
        infos.createGraph();
    }else {
        var choiceContainer = $("#choicesConnectTimeOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotConnectTimeOverTime", "#overviewConnectTimeOverTime");
        $('#footerConnectTimeOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var responseTimePercentilesOverTimeInfos = {
        data: {"result": {"minY": 9.0, "minX": 1.79648694E12, "maxY": 1983.0, "series": [{"data": [[1.79648694E12, 1757.0], [1.79648706E12, 1674.0], [1.796487E12, 1983.0]], "isOverall": false, "label": "Max", "isController": false}, {"data": [[1.79648694E12, 1111.0], [1.79648706E12, 1084.0], [1.796487E12, 1111.0]], "isOverall": false, "label": "90th percentile", "isController": false}, {"data": [[1.79648694E12, 1392.4599999999991], [1.79648706E12, 1362.5599999999995], [1.796487E12, 1359.0]], "isOverall": false, "label": "99th percentile", "isController": false}, {"data": [[1.79648694E12, 1197.2999999999993], [1.79648706E12, 1160.0], [1.796487E12, 1187.0]], "isOverall": false, "label": "95th percentile", "isController": false}, {"data": [[1.79648694E12, 9.0], [1.79648706E12, 133.0], [1.796487E12, 100.0]], "isOverall": false, "label": "Min", "isController": false}, {"data": [[1.79648694E12, 774.0], [1.79648706E12, 817.0], [1.796487E12, 873.0]], "isOverall": false, "label": "Median", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79648706E12, "title": "Response Time Percentiles Over Time (successful requests only)"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true,
                        fill: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Response Time in ms",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: '#legendResponseTimePercentilesOverTime'
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s : at %x Response time was %y ms"
                }
            };
        },
        createGraph: function () {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesResponseTimePercentilesOverTime"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotResponseTimePercentilesOverTime"), dataset, options);
            // setup overview
            $.plot($("#overviewResponseTimePercentilesOverTime"), dataset, prepareOverviewOptions(options));
        }
};

// Response Time Percentiles Over Time
function refreshResponseTimePercentilesOverTime(fixTimestamps) {
    var infos = responseTimePercentilesOverTimeInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotResponseTimePercentilesOverTime"))) {
        infos.createGraph();
    }else {
        var choiceContainer = $("#choicesResponseTimePercentilesOverTime");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimePercentilesOverTime", "#overviewResponseTimePercentilesOverTime");
        $('#footerResponseTimePercentilesOverTime .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};


var responseTimeVsRequestInfos = {
    data: {"result": {"minY": 183.5, "minX": 71.0, "maxY": 1132.5, "series": [{"data": [[71.0, 784.0], [162.0, 980.5], [160.0, 998.5], [174.0, 591.0], [175.0, 946.0], [169.0, 932.0], [177.0, 645.5], [179.0, 918.0], [180.0, 1015.0], [181.0, 1023.0], [190.0, 734.0], [191.0, 1037.0], [184.0, 1042.0], [194.0, 695.5], [192.0, 736.0], [199.0, 866.0], [198.0, 1017.0], [197.0, 972.5], [205.0, 583.5], [206.0, 556.5], [207.0, 749.0], [204.0, 1036.0], [202.0, 896.0], [211.0, 183.5], [208.0, 973.0], [210.0, 1013.0], [209.0, 1075.0], [217.0, 379.0], [219.0, 298.0], [218.0, 324.0], [223.0, 888.5], [221.0, 447.0], [220.0, 970.5], [222.0, 939.0], [228.0, 470.5], [224.0, 1029.5], [230.0, 904.0], [227.0, 859.0], [226.0, 887.5], [225.0, 1075.0], [234.0, 1132.5], [237.0, 801.0], [239.0, 920.0], [233.0, 854.0], [236.0, 736.5], [238.0, 989.0], [232.0, 810.0], [246.0, 774.0], [247.0, 840.0], [242.0, 876.5], [244.0, 1059.0], [243.0, 838.0], [245.0, 841.5], [248.0, 974.5], [250.0, 837.5], [253.0, 774.0], [254.0, 801.5], [249.0, 888.0], [251.0, 841.0], [270.0, 839.5], [265.0, 814.0], [268.0, 849.5], [260.0, 962.0], [267.0, 713.0], [259.0, 799.0], [274.0, 735.0], [279.0, 881.0], [286.0, 779.0], [277.0, 958.0], [283.0, 792.0], [281.0, 745.0], [276.0, 801.5], [285.0, 672.0], [273.0, 765.0], [272.0, 878.5], [302.0, 785.5], [289.0, 757.0], [288.0, 755.5], [294.0, 831.5], [322.0, 768.0]], "isOverall": false, "label": "Successes", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 1000, "maxX": 322.0, "title": "Response Time Vs Request"}},
    getOptions: function() {
        return {
            series: {
                lines: {
                    show: false
                },
                points: {
                    show: true
                }
            },
            xaxis: {
                axisLabel: "Global number of requests per second",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            yaxis: {
                axisLabel: "Median Response Time in ms",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            legend: {
                noColumns: 2,
                show: true,
                container: '#legendResponseTimeVsRequest'
            },
            selection: {
                mode: 'xy'
            },
            grid: {
                hoverable: true // IMPORTANT! this is needed for tooltip to work
            },
            tooltip: true,
            tooltipOpts: {
                content: "%s : Median response time at %x req/s was %y ms"
            },
            colors: ["#9ACD32", "#FF6347"]
        };
    },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesResponseTimeVsRequest"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotResponseTimeVsRequest"), dataset, options);
        // setup overview
        $.plot($("#overviewResponseTimeVsRequest"), dataset, prepareOverviewOptions(options));

    }
};

// Response Time vs Request
function refreshResponseTimeVsRequest() {
    var infos = responseTimeVsRequestInfos;
    prepareSeries(infos.data);
    if (isGraph($("#flotResponseTimeVsRequest"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesResponseTimeVsRequest");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotResponseTimeVsRequest", "#overviewResponseTimeVsRequest");
        $('#footerResponseRimeVsRequest .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};


var latenciesVsRequestInfos = {
    data: {"result": {"minY": 182.0, "minX": 71.0, "maxY": 1127.0, "series": [{"data": [[71.0, 781.0], [162.0, 973.5], [160.0, 996.0], [174.0, 584.0], [175.0, 942.0], [169.0, 930.0], [177.0, 643.0], [179.0, 912.0], [180.0, 1014.0], [181.0, 1019.0], [190.0, 730.0], [191.0, 1032.0], [184.0, 1039.0], [194.0, 691.0], [192.0, 732.0], [199.0, 857.0], [198.0, 1011.0], [197.0, 968.5], [205.0, 582.0], [206.0, 554.5], [207.0, 746.0], [204.0, 1035.0], [202.0, 891.5], [211.0, 182.0], [208.0, 971.0], [210.0, 1011.5], [209.0, 1073.0], [217.0, 373.5], [219.0, 294.0], [218.0, 320.0], [223.0, 886.0], [221.0, 442.0], [220.0, 968.5], [222.0, 937.0], [228.0, 468.0], [224.0, 1024.5], [230.0, 902.0], [227.0, 855.5], [226.0, 884.0], [225.0, 1074.0], [234.0, 1127.0], [237.0, 798.0], [239.0, 918.0], [233.0, 850.0], [236.0, 735.5], [238.0, 987.0], [232.0, 807.5], [246.0, 771.5], [247.0, 838.0], [242.0, 874.0], [244.0, 1056.0], [243.0, 836.0], [245.0, 838.5], [248.0, 972.0], [250.0, 834.0], [253.0, 771.0], [254.0, 797.0], [249.0, 885.0], [251.0, 836.0], [270.0, 835.5], [265.0, 812.0], [268.0, 846.0], [260.0, 958.5], [267.0, 711.0], [259.0, 792.0], [274.0, 732.5], [279.0, 879.0], [286.0, 777.0], [277.0, 957.0], [283.0, 781.0], [281.0, 738.0], [276.0, 799.0], [285.0, 670.0], [273.0, 763.0], [272.0, 875.5], [302.0, 784.0], [289.0, 756.0], [288.0, 753.0], [294.0, 830.5], [322.0, 768.0]], "isOverall": false, "label": "Successes", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 1000, "maxX": 322.0, "title": "Latencies Vs Request"}},
    getOptions: function() {
        return{
            series: {
                lines: {
                    show: false
                },
                points: {
                    show: true
                }
            },
            xaxis: {
                axisLabel: "Global number of requests per second",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            yaxis: {
                axisLabel: "Median Latency in ms",
                axisLabelUseCanvas: true,
                axisLabelFontSizePixels: 12,
                axisLabelFontFamily: 'Verdana, Arial',
                axisLabelPadding: 20,
            },
            legend: { noColumns: 2,show: true, container: '#legendLatencyVsRequest' },
            selection: {
                mode: 'xy'
            },
            grid: {
                hoverable: true // IMPORTANT! this is needed for tooltip to work
            },
            tooltip: true,
            tooltipOpts: {
                content: "%s : Median Latency time at %x req/s was %y ms"
            },
            colors: ["#9ACD32", "#FF6347"]
        };
    },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesLatencyVsRequest"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotLatenciesVsRequest"), dataset, options);
        // setup overview
        $.plot($("#overviewLatenciesVsRequest"), dataset, prepareOverviewOptions(options));
    }
};

// Latencies vs Request
function refreshLatenciesVsRequest() {
        var infos = latenciesVsRequestInfos;
        prepareSeries(infos.data);
        if(isGraph($("#flotLatenciesVsRequest"))){
            infos.createGraph();
        }else{
            var choiceContainer = $("#choicesLatencyVsRequest");
            createLegend(choiceContainer, infos);
            infos.createGraph();
            setGraphZoomable("#flotLatenciesVsRequest", "#overviewLatenciesVsRequest");
            $('#footerLatenciesVsRequest .legendColorBox > div').each(function(i){
                $(this).clone().prependTo(choiceContainer.find("li").eq(i));
            });
        }
};

var hitsPerSecondInfos = {
        data: {"result": {"minY": 81.18333333333334, "minX": 1.79648694E12, "maxY": 236.9, "series": [{"data": [[1.79648694E12, 144.21666666666667], [1.79648706E12, 81.18333333333334], [1.796487E12, 236.9]], "isOverall": false, "label": "hitsPerSecond", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79648706E12, "title": "Hits Per Second"}},
        getOptions: function() {
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of hits / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendHitsPerSecond"
                },
                selection: {
                    mode : 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y.2 hits/sec"
                }
            };
        },
        createGraph: function createGraph() {
            var data = this.data;
            var dataset = prepareData(data.result.series, $("#choicesHitsPerSecond"));
            var options = this.getOptions();
            prepareOptions(options, data);
            $.plot($("#flotHitsPerSecond"), dataset, options);
            // setup overview
            $.plot($("#overviewHitsPerSecond"), dataset, prepareOverviewOptions(options));
        }
};

// Hits per second
function refreshHitsPerSecond(fixTimestamps) {
    var infos = hitsPerSecondInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if (isGraph($("#flotHitsPerSecond"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesHitsPerSecond");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotHitsPerSecond", "#overviewHitsPerSecond");
        $('#footerHitsPerSecond .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
}

var codesPerSecondInfos = {
        data: {"result": {"minY": 84.51666666666667, "minX": 1.79648694E12, "maxY": 236.9, "series": [{"data": [[1.79648694E12, 140.88333333333333], [1.79648706E12, 84.51666666666667], [1.796487E12, 236.9]], "isOverall": false, "label": "200", "isController": false}], "supportsControllersDiscrimination": false, "granularity": 60000, "maxX": 1.79648706E12, "title": "Codes Per Second"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of responses / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendCodesPerSecond"
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "Number of Response Codes %s at %x was %y.2 responses / sec"
                }
            };
        },
    createGraph: function() {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesCodesPerSecond"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotCodesPerSecond"), dataset, options);
        // setup overview
        $.plot($("#overviewCodesPerSecond"), dataset, prepareOverviewOptions(options));
    }
};

// Codes per second
function refreshCodesPerSecond(fixTimestamps) {
    var infos = codesPerSecondInfos;
    prepareSeries(infos.data);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotCodesPerSecond"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesCodesPerSecond");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotCodesPerSecond", "#overviewCodesPerSecond");
        $('#footerCodesPerSecond .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var transactionsPerSecondInfos = {
        data: {"result": {"minY": 84.51666666666667, "minX": 1.79648694E12, "maxY": 236.9, "series": [{"data": [[1.79648694E12, 140.88333333333333], [1.79648706E12, 84.51666666666667], [1.796487E12, 236.9]], "isOverall": false, "label": "POST /note/detail-success", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79648706E12, "title": "Transactions Per Second"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of transactions / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendTransactionsPerSecond"
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y transactions / sec"
                }
            };
        },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesTransactionsPerSecond"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotTransactionsPerSecond"), dataset, options);
        // setup overview
        $.plot($("#overviewTransactionsPerSecond"), dataset, prepareOverviewOptions(options));
    }
};

// Transactions per second
function refreshTransactionsPerSecond(fixTimestamps) {
    var infos = transactionsPerSecondInfos;
    prepareSeries(infos.data);
    if(infos.data.result.series.length == 0) {
        setEmptyGraph("#bodyTransactionsPerSecond");
        return;
    }
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotTransactionsPerSecond"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesTransactionsPerSecond");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotTransactionsPerSecond", "#overviewTransactionsPerSecond");
        $('#footerTransactionsPerSecond .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

var totalTPSInfos = {
        data: {"result": {"minY": 84.51666666666667, "minX": 1.79648694E12, "maxY": 236.9, "series": [{"data": [[1.79648694E12, 140.88333333333333], [1.79648706E12, 84.51666666666667], [1.796487E12, 236.9]], "isOverall": false, "label": "Transaction-success", "isController": false}, {"data": [], "isOverall": false, "label": "Transaction-failure", "isController": false}], "supportsControllersDiscrimination": true, "granularity": 60000, "maxX": 1.79648706E12, "title": "Total Transactions Per Second"}},
        getOptions: function(){
            return {
                series: {
                    lines: {
                        show: true
                    },
                    points: {
                        show: true
                    }
                },
                xaxis: {
                    mode: "time",
                    timeformat: getTimeFormat(this.data.result.granularity),
                    axisLabel: getElapsedTimeLabel(this.data.result.granularity),
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20,
                },
                yaxis: {
                    axisLabel: "Number of transactions / sec",
                    axisLabelUseCanvas: true,
                    axisLabelFontSizePixels: 12,
                    axisLabelFontFamily: 'Verdana, Arial',
                    axisLabelPadding: 20
                },
                legend: {
                    noColumns: 2,
                    show: true,
                    container: "#legendTotalTPS"
                },
                selection: {
                    mode: 'xy'
                },
                grid: {
                    hoverable: true // IMPORTANT! this is needed for tooltip to
                                    // work
                },
                tooltip: true,
                tooltipOpts: {
                    content: "%s at %x was %y transactions / sec"
                },
                colors: ["#9ACD32", "#FF6347"]
            };
        },
    createGraph: function () {
        var data = this.data;
        var dataset = prepareData(data.result.series, $("#choicesTotalTPS"));
        var options = this.getOptions();
        prepareOptions(options, data);
        $.plot($("#flotTotalTPS"), dataset, options);
        // setup overview
        $.plot($("#overviewTotalTPS"), dataset, prepareOverviewOptions(options));
    }
};

// Total Transactions per second
function refreshTotalTPS(fixTimestamps) {
    var infos = totalTPSInfos;
    // We want to ignore seriesFilter
    prepareSeries(infos.data, false, true);
    if(fixTimestamps) {
        fixTimeStamps(infos.data.result.series, 28800000);
    }
    if(isGraph($("#flotTotalTPS"))){
        infos.createGraph();
    }else{
        var choiceContainer = $("#choicesTotalTPS");
        createLegend(choiceContainer, infos);
        infos.createGraph();
        setGraphZoomable("#flotTotalTPS", "#overviewTotalTPS");
        $('#footerTotalTPS .legendColorBox > div').each(function(i){
            $(this).clone().prependTo(choiceContainer.find("li").eq(i));
        });
    }
};

// Collapse the graph matching the specified DOM element depending the collapsed
// status
function collapse(elem, collapsed){
    if(collapsed){
        $(elem).parent().find(".fa-chevron-up").removeClass("fa-chevron-up").addClass("fa-chevron-down");
    } else {
        $(elem).parent().find(".fa-chevron-down").removeClass("fa-chevron-down").addClass("fa-chevron-up");
        if (elem.id == "bodyBytesThroughputOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshBytesThroughputOverTime(true);
            }
            document.location.href="#bytesThroughputOverTime";
        } else if (elem.id == "bodyLatenciesOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshLatenciesOverTime(true);
            }
            document.location.href="#latenciesOverTime";
        } else if (elem.id == "bodyCustomGraph") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshCustomGraph(true);
            }
            document.location.href="#responseCustomGraph";
        } else if (elem.id == "bodyConnectTimeOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshConnectTimeOverTime(true);
            }
            document.location.href="#connectTimeOverTime";
        } else if (elem.id == "bodyResponseTimePercentilesOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshResponseTimePercentilesOverTime(true);
            }
            document.location.href="#responseTimePercentilesOverTime";
        } else if (elem.id == "bodyResponseTimeDistribution") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshResponseTimeDistribution();
            }
            document.location.href="#responseTimeDistribution" ;
        } else if (elem.id == "bodySyntheticResponseTimeDistribution") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshSyntheticResponseTimeDistribution();
            }
            document.location.href="#syntheticResponseTimeDistribution" ;
        } else if (elem.id == "bodyActiveThreadsOverTime") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshActiveThreadsOverTime(true);
            }
            document.location.href="#activeThreadsOverTime";
        } else if (elem.id == "bodyTimeVsThreads") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshTimeVsThreads();
            }
            document.location.href="#timeVsThreads" ;
        } else if (elem.id == "bodyCodesPerSecond") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshCodesPerSecond(true);
            }
            document.location.href="#codesPerSecond";
        } else if (elem.id == "bodyTransactionsPerSecond") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshTransactionsPerSecond(true);
            }
            document.location.href="#transactionsPerSecond";
        } else if (elem.id == "bodyTotalTPS") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshTotalTPS(true);
            }
            document.location.href="#totalTPS";
        } else if (elem.id == "bodyResponseTimeVsRequest") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshResponseTimeVsRequest();
            }
            document.location.href="#responseTimeVsRequest";
        } else if (elem.id == "bodyLatenciesVsRequest") {
            if (isGraph($(elem).find('.flot-chart-content')) == false) {
                refreshLatenciesVsRequest();
            }
            document.location.href="#latencyVsRequest";
        }
    }
}

/*
 * Activates or deactivates all series of the specified graph (represented by id parameter)
 * depending on checked argument.
 */
function toggleAll(id, checked){
    var placeholder = document.getElementById(id);

    var cases = $(placeholder).find(':checkbox');
    cases.prop('checked', checked);
    $(cases).parent().children().children().toggleClass("legend-disabled", !checked);

    var choiceContainer;
    if ( id == "choicesBytesThroughputOverTime"){
        choiceContainer = $("#choicesBytesThroughputOverTime");
        refreshBytesThroughputOverTime(false);
    } else if(id == "choicesResponseTimesOverTime"){
        choiceContainer = $("#choicesResponseTimesOverTime");
        refreshResponseTimeOverTime(false);
    }else if(id == "choicesResponseCustomGraph"){
        choiceContainer = $("#choicesResponseCustomGraph");
        refreshCustomGraph(false);
    } else if ( id == "choicesLatenciesOverTime"){
        choiceContainer = $("#choicesLatenciesOverTime");
        refreshLatenciesOverTime(false);
    } else if ( id == "choicesConnectTimeOverTime"){
        choiceContainer = $("#choicesConnectTimeOverTime");
        refreshConnectTimeOverTime(false);
    } else if ( id == "choicesResponseTimePercentilesOverTime"){
        choiceContainer = $("#choicesResponseTimePercentilesOverTime");
        refreshResponseTimePercentilesOverTime(false);
    } else if ( id == "choicesResponseTimePercentiles"){
        choiceContainer = $("#choicesResponseTimePercentiles");
        refreshResponseTimePercentiles();
    } else if(id == "choicesActiveThreadsOverTime"){
        choiceContainer = $("#choicesActiveThreadsOverTime");
        refreshActiveThreadsOverTime(false);
    } else if ( id == "choicesTimeVsThreads"){
        choiceContainer = $("#choicesTimeVsThreads");
        refreshTimeVsThreads();
    } else if ( id == "choicesSyntheticResponseTimeDistribution"){
        choiceContainer = $("#choicesSyntheticResponseTimeDistribution");
        refreshSyntheticResponseTimeDistribution();
    } else if ( id == "choicesResponseTimeDistribution"){
        choiceContainer = $("#choicesResponseTimeDistribution");
        refreshResponseTimeDistribution();
    } else if ( id == "choicesHitsPerSecond"){
        choiceContainer = $("#choicesHitsPerSecond");
        refreshHitsPerSecond(false);
    } else if(id == "choicesCodesPerSecond"){
        choiceContainer = $("#choicesCodesPerSecond");
        refreshCodesPerSecond(false);
    } else if ( id == "choicesTransactionsPerSecond"){
        choiceContainer = $("#choicesTransactionsPerSecond");
        refreshTransactionsPerSecond(false);
    } else if ( id == "choicesTotalTPS"){
        choiceContainer = $("#choicesTotalTPS");
        refreshTotalTPS(false);
    } else if ( id == "choicesResponseTimeVsRequest"){
        choiceContainer = $("#choicesResponseTimeVsRequest");
        refreshResponseTimeVsRequest();
    } else if ( id == "choicesLatencyVsRequest"){
        choiceContainer = $("#choicesLatencyVsRequest");
        refreshLatenciesVsRequest();
    }
    var color = checked ? "black" : "#818181";
    if(choiceContainer != null) {
        choiceContainer.find("label").each(function(){
            this.style.color = color;
        });
    }
}

